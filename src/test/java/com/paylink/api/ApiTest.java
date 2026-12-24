package com.paylink.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.paylink.accounts.User;
import com.paylink.accounts.UserRole;
import com.paylink.common.Json;
import com.paylink.mockbillers.MockBillerServer.Mode;
import com.paylink.support.IntegrationTest;

/** Tests the REST API over real HTTP: status codes, security and JSON. */
class ApiTest extends IntegrationTest {

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    void customerJourney() throws Exception {
        assertEquals(201, post("/api/users/register", null, Map.of("fullName", "Sara", "email", "sara@test.example",
                "phone", PHONE, "password", "secret-password")).statusCode());
        assertEquals(409, post("/api/users/register", null, Map.of("fullName", "Sara", "email", "SARA@test.example",
                "phone", PHONE, "password", "secret-password")).statusCode());
        String token = login("sara@test.example");

        assertEquals(200, post("/api/wallet/topups", token,
                Map.of("amount", "1000.00", "cardToken", "tok_x", "idempotencyKey", "t1")).statusCode());

        Map<String, Object> quote = body(post("/api/bills/inquiry", token,
                Map.of("serviceId", serviceId("ELECTRICITY"), "billReference", METER)));
        assertEquals(0, money("352.50").compareTo(new BigDecimal(quote.get("total").toString())));

        HttpResponse<String> paid = post("/api/payments", token, payment("ELECTRICITY", "350.00", "k1"));
        assertEquals(201, paid.statusCode());
        assertEquals("COMPLETED", body(paid).get("status"));
        assertFalse(paid.body().contains("idempotencyKey"));

        HttpResponse<String> repeated = post("/api/payments", token, payment("ELECTRICITY", "350.00", "k1"));
        assertEquals(body(paid).get("paymentId"), body(repeated).get("paymentId"));

        assertTrue(get("/api/wallet", token).body().contains("647.5"));
        assertTrue(get("/api/wallet/transactions", token).body().contains("CAPTURE"));
        assertTrue(get("/api/payments", token).body().contains("COMPLETED"));
    }

    @Test
    void statusCodesTellWhatHappened() throws Exception {
        User sara = newCustomer("100.00");
        String token = login(sara.getEmail());

        assertEquals(422, post("/api/payments", token, payment("ELECTRICITY", "350.00", "k1")).statusCode());
        MOCKS.setMode("ELECTROCO", Mode.DOWN, 0);
        assertEquals(202, post("/api/payments", token, payment("ELECTRICITY", "50.00", "k2")).statusCode());
        assertEquals(400, post("/api/payments", token, payment("ELECTRICITY", "50.001", "k3")).statusCode());
        assertEquals(400, post("/api/payments", token, Map.of()).statusCode());
        assertEquals(400, post("/api/bills/inquiry", token, Map.of("serviceId", serviceId("ELECTRICITY"),
                "billReference", "not-a-meter")).statusCode());
        assertEquals(404, get("/api/no-such-page", token).statusCode());
    }

    @Test
    void rolesAreEnforced() throws Exception {
        User sara = newCustomer("500.00");
        User omar = newCustomer("500.00");
        String saraToken = login(sara.getEmail());

        assertEquals(401, get("/api/wallet", null).statusCode());
        assertEquals(401, get("/api/wallet", saraToken.substring(0, saraToken.lastIndexOf('.') + 1) + "forged").statusCode());
        assertEquals(403, get("/api/admin/settings", saraToken).statusCode());
        assertEquals(403, get("/api/support/refund-requests", saraToken).statusCode());
        assertEquals(403, post("/api/billers", saraToken, Map.of("code", "EVIL", "name", "Evil")).statusCode());

        Object paymentId = body(post("/api/payments", saraToken, payment("ELECTRICITY", "50.00", "k1"))).get("paymentId");
        assertEquals(200, get("/api/payments/" + paymentId, saraToken).statusCode());
        assertEquals(404, get("/api/payments/" + paymentId, login(omar.getEmail())).statusCode());
        assertEquals(401, post("/api/users/login", null,
                Map.of("email", sara.getEmail(), "password", "wrong-password")).statusCode());
    }

    @Test
    void adminManagesCatalogFeesAndReports() throws Exception {
        String admin = login(newUser(UserRole.ADMIN, null).getEmail());
        User sara = newCustomer("500.00");
        pay(sara, "WATER", "180.00", "k1");

        assertTrue(get("/api/billers", admin).body().contains("ELECTROCO"));
        assertTrue(get("/api/billers/" + billerId("ELECTROCO") + "/services", admin).body().contains("Meter number"));
        assertEquals(200, send("PUT", "/api/billers/" + billerId("AQUACO"), admin,
                Json.write(Map.of("name", "AquaCo", "status", "DISABLED")), "application/json").statusCode());
        assertEquals(409, post("/api/payments", login(sara.getEmail()), payment("WATER", "10.00", "k2")).statusCode());
        assertEquals(200, send("PUT", "/api/billers/" + billerId("AQUACO"), admin,
                Json.write(Map.of("name", "AquaCo", "status", "ACTIVE")), "application/json").statusCode());

        assertEquals(200, send("PUT", "/api/admin/settings/limit.payment.max", admin,
                "{\"value\":\"10000.00\"}", "application/json").statusCode());
        assertEquals(200, get("/api/admin/services/" + serviceId("WATER") + "/fee-rules", admin).statusCode());
        assertEquals(200, post("/api/admin/users/" + sara.getUserId() + "/verify", admin, Map.of()).statusCode());
        assertTrue(get("/api/admin/audit-log", admin).body().contains("BILLER_UPDATED"));

        Map<String, Object> report = body(get("/api/admin/reports/daily", admin));
        assertEquals(1, ((Number) report.get("completedPayments")).intValue());
    }

    @Test
    void agentAndSupportJourney() throws Exception {
        User sara = newCustomer(null);
        String agent = login(newAgent("1000.00").getEmail());
        String support = login(newUser(UserRole.SUPPORT, null).getEmail());

        Map<String, Object> request = Map.of("customerEmail", sara.getEmail(), "serviceId", serviceId("ELECTRICITY"),
                "billReference", METER, "amount", "350.00", "idempotencyKey", "a1");
        Map<String, Object> payment = body(post("/api/agent/payments", agent, request));
        assertEquals("COMPLETED", payment.get("status"));
        assertTrue(get("/api/agent/commissions", agent).body().contains("commissionAmount"));
        assertEquals(200, post("/api/agent/wallet-topups", agent, Map.of("customerEmail", sara.getEmail(),
                "amount", "100.00", "idempotencyKey", "c1")).statusCode());

        String details = get("/api/support/payments/" + payment.get("reference"), support).body();
        assertTrue(details.contains("SENT_TO_BILLER") && details.contains("CONFIRMED"), details);

        String accounts = "/api/support/accounts/" + sara.getUserId();
        assertEquals(200, post(accounts + "/block", support, Map.of("reason", "Lost phone")).statusCode());
        assertEquals(204, post(accounts + "/unblock", support, Map.of()).statusCode());

        HttpResponse<String> upload = send("POST", "/api/support/reconciliation/AQUACO/" + LocalDate.now(clock),
                support, "reference,biller_reference,amount\nPL-X,R,1.00\n", "text/csv");
        assertEquals(202, upload.statusCode());
        outboxRelay.publishDueEvents();
        assertTrue(get("/api/support/reconciliation/" + body(upload).get("reportId"), support).body()
                .contains("UNKNOWN_REFERENCE"));
    }

    @Test
    void topUpNetCallbackNeedsAValidSignature() throws Exception {
        HttpRequest forged = HttpRequest.newBuilder(uri("/api/callbacks/topupnet"))
                .header("X-Signature", "forged")
                .POST(HttpRequest.BodyPublishers.ofString("{\"transactionId\":\"PL-1\",\"status\":\"success\"}")).build();
        assertEquals(401, client.send(forged, HttpResponse.BodyHandlers.ofString()).statusCode());
    }

    @Test
    void publicPagesNeedNoLogin() throws Exception {
        assertEquals(200, get("/actuator/health", null).statusCode());
        assertEquals(200, get("/openapi.yaml", null).statusCode());
        assertEquals(200, get("/", null).statusCode());
    }

    // ---------- Helpers ----------

    private Map<String, Object> payment(String serviceType, String amount, String key) {
        return Map.of("serviceId", serviceId(serviceType), "billReference", METER, "amount", amount, "idempotencyKey", key);
    }

    private String login(String email) throws Exception {
        return (String) body(post("/api/users/login", null,
                Map.of("email", email, "password", "secret-password"))).get("token");
    }

    private HttpResponse<String> post(String path, String token, Map<String, ?> body) throws Exception {
        return send("POST", path, token, Json.write(body), "application/json");
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        return send("GET", path, token, null, null);
    }

    private HttpResponse<String> send(String method, String path, String token, String body, String type) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(uri(path)).method(method, body == null
                ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        if (type != null) {
            request.header("Content-Type", type);
        }
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static Map<String, Object> body(HttpResponse<String> response) {
        return Json.readMap(response.body());
    }
}
