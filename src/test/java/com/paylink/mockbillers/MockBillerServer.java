package com.paylink.mockbillers;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * ElectroCo (v1 and v2), AquaCo, TopUpNet and the SMS/push/email provider in one small program.
 * It uses only the JDK. In Eclipse: right click, Run As, Java Application. In Docker it has its own image.
 *
 * It can be told to misbehave:
 *   POST /control?target=ELECTROCO&mode=SLOW&delayMs=12000
 * Targets: ELECTROCO, AQUACO, TOPUPNET, MESSAGES. Modes: see Mode.
 */
public class MockBillerServer implements AutoCloseable {

    public enum Mode {
        /** Normal behaviour. */
        OK,
        /** Refuses every payment with an error code. */
        REFUSE,
        /** Takes the payment, but the answer comes too late. */
        SLOW,
        /** Loses the payment, and the answer also comes too late. */
        LOST,
        /** Answers with HTTP 503. */
        DOWN,
        /** TopUpNet only: takes the payment and calls back twice. */
        DOUBLE_CALLBACK,
        /** TopUpNet only: takes the payment and never calls back. */
        NO_CALLBACK
    }

    public record Paid(String biller, String reference, String receipt, BigDecimal amount, LocalDate date, String error) {
    }

    public record SentMessage(String channel, String to, String text) {
    }

    private record Setting(Mode mode, long delayMs) {
    }

    static {
        // Without this the JDK server waits 40 ms before it sends small answers (Nagle's algorithm).
        System.setProperty("sun.net.httpserver.nodelay", "true");
    }

    private static final BigDecimal ELECTRICITY_BILL = new BigDecimal("350.00");
    private static final BigDecimal WATER_BILL = new BigDecimal("180.00");
    private static final String UNKNOWN_CUSTOMER = "000000";
    private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");

    private final HttpServer server;
    private final String electroCoSecret;
    private final String topUpNetSecret;
    private final Map<String, Setting> settings = new ConcurrentHashMap<>();
    private final Map<String, Paid> payments = new ConcurrentHashMap<>();
    private final Map<String, Integer> requestCount = new ConcurrentHashMap<>();
    private final List<SentMessage> messages = new CopyOnWriteArrayList<>();
    private final ScheduledExecutorService callbacks = Executors.newScheduledThreadPool(2);
    private final HttpClient client = HttpClient.newHttpClient();

    public MockBillerServer(int port, String electroCoSecret, String topUpNetSecret) throws IOException {
        this.electroCoSecret = electroCoSecret;
        this.topUpNetSecret = topUpNetSecret;
        this.server = HttpServer.create(new InetSocketAddress(port), 200);
        server.setExecutor(Executors.newCachedThreadPool());
        route("/electroco/v1/", this::electroCoV1);
        route("/electroco/v2/", this::electroCoV2);
        route("/aquaco/", this::aquaCo);
        route("/topupnet/v1/", this::topUpNet);
        route("/messages/", this::message);
        route("/control", this::control);
        route("/health", exchange -> new Reply(200, "{\"status\":\"UP\"}"));
        server.start();
    }

    public static void main(String[] args) throws IOException {
        MockBillerServer mock = new MockBillerServer(
                Integer.parseInt(env("PORT", "9090")),
                env("ELECTROCO_SECRET", "electroco-dev-secret"),
                env("TOPUPNET_SECRET", "topupnet-dev-secret"));
        log("Mock billers are listening on port " + mock.port());
    }

    // ---------- Used by the tests ----------

    public int port() {
        return server.getAddress().getPort();
    }

    public void setMode(String target, Mode mode, long delayMs) {
        settings.put(target, new Setting(mode, delayMs));
    }

    public void reset() {
        settings.clear();
        payments.clear();
        requestCount.clear();
        messages.clear();
    }

    /** How many payment requests arrived with this reference. */
    public int requestsFor(String reference) {
        return requestCount.getOrDefault(reference, 0);
    }

    public boolean hasPaid(String reference) {
        Paid paid = payments.get(reference);
        return paid != null && paid.error() == null;
    }

    public List<SentMessage> messages() {
        return messages;
    }

    @Override
    public void close() {
        server.stop(0);
        callbacks.shutdownNow();
    }

    // ---------- ElectroCo ----------

    private Reply electroCoV1(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath().substring("/electroco/v1/".length());
        String body = read(exchange);
        if (path.startsWith("bills/")) {
            String meter = path.substring("bills/".length());
            return meter.startsWith(UNKNOWN_CUSTOMER)
                    ? new Reply(404, "{\"message\":\"unknown meter\"}")
                    : new Reply(200, "{\"meterNumber\":\"" + meter + "\",\"customerName\":\"Customer " + meter
                            + "\",\"amount\":\"" + ELECTRICITY_BILL + "\"}");
        }
        if (path.startsWith("settlements/")) {
            return settlement("ELECTROCO", path, false);
        }
        Paid paid = path.equals("payments")
                ? pay("ELECTROCO", json(body, "reference"), new BigDecimal(json(body, "amount")), ELECTRICITY_BILL)
                : payments.get(path.substring("payments/".length()));
        if (paid == null) {
            return new Reply(404, "{\"message\":\"unknown reference\"}");
        }
        return paid.error() == null
                ? new Reply(200, "{\"status\":\"PAID\",\"receipt\":\"" + paid.receipt() + "\"}")
                : new Reply(422, "{\"status\":\"REFUSED\",\"errorCode\":\"E-1\",\"message\":\"" + paid.error() + "\"}");
    }

    private Reply electroCoV2(HttpExchange exchange) throws IOException {
        String fullPath = exchange.getRequestURI().getPath().substring("/electroco".length());
        String path = fullPath.substring("/v2/".length());
        String body = read(exchange);

        String timestamp = exchange.getRequestHeaders().getFirst("X-Timestamp");
        String expected = sign(electroCoSecret,
                String.join("\n", String.valueOf(timestamp), exchange.getRequestMethod(), fullPath, body));
        if (!expected.equals(exchange.getRequestHeaders().getFirst("X-Signature"))) {
            return new Reply(401, "{\"error_text\":\"invalid signature\"}");
        }

        if (path.startsWith("invoices/")) {
            String meter = path.substring("invoices/".length());
            return meter.startsWith(UNKNOWN_CUSTOMER)
                    ? new Reply(404, "{\"error_text\":\"unknown meter\"}")
                    : new Reply(200, "{\"meter_no\":\"" + meter + "\",\"subscriber_name\":\"Customer " + meter
                            + "\",\"due_piasters\":" + ELECTRICITY_BILL.movePointRight(2).toBigInteger() + "}");
        }
        if (path.startsWith("settlements/")) {
            return settlement("ELECTROCO", path, true);
        }
        Paid paid = path.equals("payments")
                ? pay("ELECTROCO", json(body, "request_ref"),
                        new BigDecimal(json(body, "amount_piasters")).movePointLeft(2), ELECTRICITY_BILL)
                : payments.get(path.substring("payments/".length()));
        if (paid == null) {
            return new Reply(404, "{\"error_text\":\"unknown reference\"}");
        }
        return paid.error() == null
                ? new Reply(200, "{\"state\":\"SETTLED\",\"receipt_no\":\"" + paid.receipt() + "\"}")
                : new Reply(422, "{\"state\":\"DECLINED\",\"error_code\":\"D-100\",\"error_text\":\"" + paid.error() + "\"}");
    }

    // ---------- AquaCo ----------

    private Reply aquaCo(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath().substring("/aquaco/".length());
        String body = read(exchange);
        if (path.startsWith("settlements/")) {
            return settlement("AQUACO", path, false);
        }
        if (body.contains("<GetBill")) {
            return xml(xmlValue(body, "ConsumerNo").startsWith(UNKNOWN_CUSTOMER)
                    ? "<StatusCode>04</StatusCode>"
                    : "<StatusCode>00</StatusCode><ConsumerName>Customer " + xmlValue(body, "ConsumerNo")
                            + "</ConsumerName><OutstandingAmt>" + WATER_BILL + "</OutstandingAmt>");
        }
        String reference = xmlValue(body, "TxnId");
        Paid paid = body.contains("<PayBill")
                ? pay("AQUACO", reference, new BigDecimal(xmlValue(body, "Amt")), WATER_BILL)
                : payments.get(reference);
        if (paid == null) {
            return xml("<StatusCode>44</StatusCode>");
        }
        return xml(paid.error() == null
                ? "<StatusCode>00</StatusCode><ReceiptNo>" + paid.receipt() + "</ReceiptNo>"
                : "<StatusCode>17</StatusCode>");
    }

    private static Reply xml(String content) {
        return new Reply(200, "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\"><soap:Body>"
                + "<Answer xmlns=\"http://aquaco.example/billing\">" + content + "</Answer></soap:Body></soap:Envelope>");
    }

    // ---------- TopUpNet ----------

    private Reply topUpNet(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath().substring("/topupnet/v1/".length());
        String body = read(exchange);
        if (path.startsWith("settlements/")) {
            return settlement("TOPUPNET", path, false);
        }
        if (!path.equals("topups")) {
            Paid paid = payments.get(path.substring("topups/".length()));
            return paid == null ? new Reply(404, "{}") : new Reply(200, topUpMessage(paid));
        }

        String callbackUrl = json(body, "callbackUrl");
        Setting setting = settingOf("TOPUPNET");
        Paid paid = pay("TOPUPNET", json(body, "transactionId"), new BigDecimal(json(body, "value")), null);
        int repeat = setting.mode() == Mode.NO_CALLBACK ? 0 : setting.mode() == Mode.DOUBLE_CALLBACK ? 2 : 1;
        long delay = Math.max(setting.delayMs(), 300);
        for (int i = 1; i <= repeat; i++) {
            callbacks.schedule(() -> sendCallback(callbackUrl, topUpMessage(paid)), delay * i, TimeUnit.MILLISECONDS);
        }
        return new Reply(202, "{\"status\":\"accepted\",\"ticket\":\"" + paid.receipt() + "\"}");
    }

    private static String topUpMessage(Paid paid) {
        return "{\"transactionId\":\"" + paid.reference() + "\",\"ticket\":\"" + paid.receipt() + "\",\"status\":\""
                + (paid.error() == null ? "success\"}" : "failed\",\"reason\":\"" + paid.error() + "\"}");
    }

    private void sendCallback(String url, String body) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .header("X-Signature", sign(topUpNetSecret, body))
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .whenComplete((response, error) -> log("Callback to " + url + ": "
                        + (error == null ? response.statusCode() + " " + response.body() : error)));
    }

    // ---------- SMS, push and email ----------

    private Reply message(HttpExchange exchange) throws IOException {
        String body = read(exchange);
        if (settingOf("MESSAGES").mode() != Mode.OK) {
            return new Reply(503, "{}");
        }
        String channel = exchange.getRequestURI().getPath().substring("/messages/".length()).toUpperCase();
        messages.add(new SentMessage(channel, json(body, "to"), json(body, "text")));
        log(channel + " to " + json(body, "to") + ": " + json(body, "text"));
        return new Reply(200, "{\"status\":\"sent\"}");
    }

    // ---------- Shared behaviour ----------

    /** Like a real biller, the same reference is only paid once: a repetition gets the first result. */
    private Paid pay(String biller, String reference, BigDecimal amount, BigDecimal billAmount) {
        requestCount.merge(reference, 1, Integer::sum);
        Setting setting = settingOf(biller);
        if (setting.mode() == Mode.DOWN) {
            throw new BillerDownException();
        }
        if (setting.mode() == Mode.LOST) {
            sleep(setting.delayMs());
            throw new BillerDownException();
        }
        Paid paid = payments.computeIfAbsent(reference, key -> {
            String error = null;
            if (setting.mode() == Mode.REFUSE) {
                error = "refused by the biller";
            } else if (billAmount != null && amount.compareTo(billAmount) > 0) {
                error = "amount is higher than the bill";
            }
            return new Paid(biller, key, "R-" + Math.abs(key.hashCode()), amount, LocalDate.now(CAIRO), error);
        });
        if (setting.mode() == Mode.SLOW) {
            sleep(setting.delayMs());
        }
        return paid;
    }

    private Reply settlement(String biller, String path, boolean piasters) {
        LocalDate date = LocalDate.parse(path.substring("settlements/".length()));
        StringBuilder csv = new StringBuilder("reference,biller_reference,amount\n");
        payments.values().stream()
                .filter(paid -> paid.biller().equals(biller) && paid.error() == null && paid.date().equals(date))
                .forEach(paid -> csv.append(paid.reference()).append(',').append(paid.receipt()).append(',')
                        .append(piasters ? paid.amount().movePointRight(2).toBigInteger() : paid.amount()).append('\n'));
        return new Reply(200, csv.toString());
    }

    private Reply control(HttpExchange exchange) {
        String query = String.valueOf(exchange.getRequestURI().getQuery());
        Matcher target = Pattern.compile("target=(\\w+)").matcher(query);
        Matcher mode = Pattern.compile("mode=(\\w+)").matcher(query);
        Matcher delay = Pattern.compile("delayMs=(\\d+)").matcher(query);
        if (!target.find() || !mode.find()) {
            return new Reply(400, "{\"message\":\"use target= and mode=\"}");
        }
        try {
            setMode(target.group(1), Mode.valueOf(mode.group(1)), delay.find() ? Long.parseLong(delay.group(1)) : 0);
        } catch (IllegalArgumentException ex) {
            return new Reply(400, "{\"message\":\"unknown mode\"}");
        }
        return new Reply(200, "{\"target\":\"" + target.group(1) + "\",\"mode\":\"" + mode.group(1) + "\"}");
    }

    private Setting settingOf(String target) {
        return settings.getOrDefault(target, new Setting(Mode.OK, 0));
    }

    // ---------- Small HTTP helpers ----------

    private record Reply(int status, String body) {
    }

    private interface Handler {
        Reply handle(HttpExchange exchange) throws IOException;
    }

    private static class BillerDownException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

    private void route(String path, Handler handler) {
        server.createContext(path, exchange -> {
            Reply reply;
            try {
                reply = handler.handle(exchange);
            } catch (BillerDownException ex) {
                reply = new Reply(503, "{}");
            } catch (RuntimeException ex) {
                log("Bad request: " + ex);
                reply = new Reply(400, "{}");
            }
            byte[] bytes = reply.body().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(reply.status(), bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
    }

    private static String read(HttpExchange exchange) throws IOException {
        return new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    private static String json(String body, String field) {
        return find("\"" + field + "\"\\s*:\\s*\"?([^\",}]*)", body);
    }

    private static String xmlValue(String body, String element) {
        return find("<" + element + ">([^<]*)<", body);
    }

    private static String find(String pattern, String text) {
        Matcher matcher = Pattern.compile(pattern).matcher(text);
        if (!matcher.find()) {
            throw new IllegalArgumentException("Missing " + pattern);
        }
        return matcher.group(1);
    }

    private static String sign(String secret, String text) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    private static String env(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : value;
    }

    private static void log(String text) {
        System.Logger logger = System.getLogger("mock-billers");
        logger.log(System.Logger.Level.INFO, text);
    }
}
