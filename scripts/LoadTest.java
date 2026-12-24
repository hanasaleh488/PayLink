import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sends a fixed number of payments per second and reports speed and correctness.
 * PayLink and the mock billers must be running with the demo accounts.
 *
 *   java scripts/LoadTest.java [payments per second = 100] [seconds = 60]
 */
public class LoadTest {

    private static final String BASE = System.getenv().getOrDefault("BASE_URL", "http://localhost:8080");
    private static final int CUSTOMERS = 50;
    private static final String VELOCITY = "/api/admin/settings/fraud.velocity.max-payments";
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1).executor(Executors.newFixedThreadPool(8, task -> {
                Thread thread = new Thread(task);
                thread.setDaemon(true); // so the program ends when main ends
                return thread;
            })).build();

    public static void main(String[] args) throws Exception {
        int perSecond = args.length > 0 ? Integer.parseInt(args[0]) : 100;
        int seconds = args.length > 1 ? Integer.parseInt(args[1]) : 60;
        int total = perSecond * seconds;

        String admin = login("admin@paylink.test", "Paylink-demo-1");
        String oldLimit = settingValue(call("GET", "/api/admin/settings", admin, null));
        System.out.println("Preparing " + CUSTOMERS + " customers...");
        List<String> tokens = new ArrayList<>();
        for (int i = 0; i < CUSTOMERS; i++) {
            String email = "load-" + UUID.randomUUID() + "@paylink.test";
            call("POST", "/api/users/register", null, "{\"fullName\":\"Load Test\",\"email\":\"" + email
                    + "\",\"phone\":\"01012345678\",\"password\":\"load-test-1\"}");
            String token = login(email, "load-test-1");
            call("POST", "/api/wallet/topups", token,
                    "{\"amount\":\"20000.00\",\"cardToken\":\"tok_load\",\"idempotencyKey\":\"start\"}");
            tokens.add(token);
        }
        String services = "";
        for (int id = 1; id <= 20 && !services.contains("ELECTRICITY"); id++) {
            services = call("GET", "/api/billers/services/" + id, admin, null);
        }
        String serviceId = find("\"serviceId\":(\\d+)", services);

        // 50 customers cannot make 100 payments per second under the normal fraud rule.
        call("PUT", VELOCITY, admin, "{\"value\":\"999999\"}");
        try {
            run(perSecond, total, tokens, serviceId);
        } finally {
            call("PUT", VELOCITY, admin, "{\"value\":\"" + oldLimit + "\"}");
        }
    }

    private static void run(int perSecond, int total, List<String> tokens, String serviceId) throws Exception {
        ConcurrentLinkedQueue<Long> times = new ConcurrentLinkedQueue<>();
        AtomicInteger completed = new AtomicInteger();
        AtomicInteger other = new AtomicInteger();
        ConcurrentLinkedQueue<String> problems = new ConcurrentLinkedQueue<>();
        List<CompletableFuture<?>> calls = new ArrayList<>();

        System.out.println("Sending " + total + " payments at " + perSecond + " per second...");
        long start = System.nanoTime();
        for (int i = 0; i < total; i++) {
            long due = start + i * 1_000_000_000L / perSecond;
            long wait = due - System.nanoTime();
            if (wait > 0) {
                TimeUnit.NANOSECONDS.sleep(wait);
            }
            HttpRequest request = request("POST", "/api/payments", tokens.get(i % tokens.size()),
                    "{\"serviceId\":" + serviceId + ",\"billReference\":\"12345678\",\"amount\":\"10.00\","
                            + "\"idempotencyKey\":\"load-" + i + "\"}");
            // Measured from the planned moment, so a queue in front of PayLink counts as waiting time.
            calls.add(CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofString()).handle((response, error) -> {
                times.add((System.nanoTime() - due) / 1_000_000);
                if (error == null && response.statusCode() == 201 && response.body().contains("\"COMPLETED\"")) {
                    completed.incrementAndGet();
                } else {
                    other.incrementAndGet();
                    problems.add(error != null ? error.toString() : response.statusCode() + " " + response.body());
                }
                return null;
            }));
        }
        CompletableFuture.allOf(calls.toArray(CompletableFuture[]::new)).join();
        double elapsed = (System.nanoTime() - start) / 1e9;

        List<Long> sorted = times.stream().sorted().toList();
        System.out.printf("Completed: %d of %d in %.1f s = %.1f payments per second%n",
                completed.get(), total, elapsed, completed.get() / elapsed);
        System.out.printf("Response time: median %d ms, 95%% below %d ms, slowest %d ms%n",
                sorted.get(total / 2), sorted.get(total * 95 / 100), sorted.get(total - 1));
        System.out.println("Not completed: " + other.get() + (problems.isEmpty() ? "" : ", for example " + problems.peek()));

        int wrong = 0;
        for (int c = 0; c < tokens.size(); c++) {
            int payments = total / tokens.size() + (c < total % tokens.size() ? 1 : 0);
            String wallet = call("GET", "/api/wallet", tokens.get(c), null);
            double available = Double.parseDouble(find("\"available\":([-0-9.]+)", wallet));
            if (Math.abs(available - (20000.00 - payments * 12.50)) > 0.001) {
                wrong++;
            }
        }
        System.out.println("Wallets with a wrong balance: " + wrong + " of " + tokens.size()
                + (other.get() > 0 ? " (payments that did not complete also count here)" : ""));
    }

    private static String login(String email, String password) throws Exception {
        return find("\"token\":\"([^\"]+)\"", call("POST", "/api/users/login", null,
                "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
    }

    private static String settingValue(String settings) {
        return find("\"settingKey\":\"fraud.velocity.max-payments\",\"settingValue\":\"(\\d+)\"", settings);
    }

    private static String call(String method, String path, String token, String body) throws Exception {
        return CLIENT.send(request(method, path, token, body), HttpResponse.BodyHandlers.ofString()).body();
    }

    private static HttpRequest request(String method, String path, String token, String body) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(BASE + path))
                .header("Content-Type", "application/json")
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return builder.build();
    }

    private static String find(String pattern, String text) {
        Matcher matcher = Pattern.compile(pattern).matcher(text);
        if (!matcher.find()) {
            throw new IllegalStateException("Unexpected answer from PayLink: " + text);
        }
        return matcher.group(1);
    }
}
