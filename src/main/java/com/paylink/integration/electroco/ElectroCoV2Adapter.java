package com.paylink.integration.electroco;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.paylink.common.Hmac;
import com.paylink.common.Json;
import com.paylink.integration.BillInquiryResult;
import com.paylink.integration.BillerAdapter;
import com.paylink.integration.BillerCallException;
import com.paylink.integration.BillerHttpClient;
import com.paylink.integration.BillerOperationResult;
import com.paylink.integration.BillerPaymentRequest;
import com.paylink.integration.SettlementCsv;
import com.paylink.integration.SettlementLine;

/**
 * ElectroCo API version 2 (the change request). Three things changed: the field names, amounts
 * are in piasters, and every request is signed. All three stay inside this class.
 *
 * Signature: HMAC-SHA256 of timestamp + newline + method + newline + path + newline + body.
 */
@Component
@ConditionalOnProperty(name = "paylink.billers.electroco.api-version", havingValue = "v2", matchIfMissing = true)
public class ElectroCoV2Adapter implements BillerAdapter {

    private static final BigDecimal PIASTERS_PER_POUND = new BigDecimal("100");

    private final BillerHttpClient http;
    private final String baseUrl;
    private final String secret;
    private final Clock clock;

    public ElectroCoV2Adapter(BillerHttpClient http,
                              @Value("${paylink.billers.electroco.url}") String baseUrl,
                              @Value("${paylink.billers.electroco.secret}") String secret,
                              Clock clock) {
        this.http = http;
        this.baseUrl = baseUrl;
        this.secret = secret;
        this.clock = clock;
    }

    @Override
    public String billerCode() {
        return "ELECTROCO";
    }

    @Override
    public BillInquiryResult inquireBill(String meterNumber) {
        BillerHttpClient.Response response = signedGet("/v2/invoices/" + meterNumber);
        if (response.status() == 404) {
            return BillInquiryResult.notFound("Unknown meter number");
        }
        Map<String, Object> invoice = Json.readMap(response.body());
        return BillInquiryResult.found((String) invoice.get("subscriber_name"),
                toPounds(new BigDecimal(invoice.get("due_piasters").toString())));
    }

    @Override
    public BillerOperationResult payBill(BillerPaymentRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("meter_no", request.billReference());
        body.put("amount_piasters", toPiasters(request.amount()));
        body.put("request_ref", request.paymentReference());

        String path = "/v2/payments";
        String json = Json.write(body);
        return toResult(http.post(baseUrl + path, json, signedHeaders("POST", path, json)));
    }

    @Override
    public BillerOperationResult queryPayment(String paymentReference) {
        return toResult(signedGet("/v2/payments/" + paymentReference));
    }

    @Override
    public String downloadSettlementFile(LocalDate businessDate) {
        BillerHttpClient.Response response = signedGet("/v2/settlements/" + businessDate);
        if (response.status() != 200) {
            throw new BillerCallException("No settlement file, HTTP " + response.status());
        }
        return response.body();
    }

    @Override
    public List<SettlementLine> parseSettlementFile(String content) {
        return SettlementCsv.parse(content).stream()
                .map(line -> new SettlementLine(line.paymentReference(), line.billerReference(), toPounds(line.amount())))
                .toList();
    }

    private static BillerOperationResult toResult(BillerHttpClient.Response response) {
        if (response.status() == 404) {
            return BillerOperationResult.notFound();
        }
        Map<String, Object> body = Json.readMap(response.body());
        if ("SETTLED".equals(body.get("state"))) {
            return BillerOperationResult.confirmed((String) body.get("receipt_no"));
        }
        if ("DECLINED".equals(body.get("state"))) {
            return BillerOperationResult.refused(String.valueOf(body.get("error_code")),
                    "ElectroCo refused the payment: " + body.get("error_text"));
        }
        return BillerOperationResult.unknown("UNEXPECTED", "Unexpected answer, HTTP " + response.status());
    }

    private BillerHttpClient.Response signedGet(String path) {
        return http.get(baseUrl + path, signedHeaders("GET", path, ""));
    }

    private Map<String, String> signedHeaders(String method, String path, String body) {
        String timestamp = String.valueOf(clock.instant().getEpochSecond());
        String signature = Hmac.sign(secret, String.join("\n", timestamp, method, path, body));
        return Map.of("Content-Type", "application/json", "X-Timestamp", timestamp, "X-Signature", signature);
    }

    /** Fails loudly instead of rounding when the amount has fractions of a piaster. */
    static long toPiasters(BigDecimal pounds) {
        return pounds.multiply(PIASTERS_PER_POUND).longValueExact();
    }

    static BigDecimal toPounds(BigDecimal piasters) {
        return piasters.divide(PIASTERS_PER_POUND, 2, RoundingMode.UNNECESSARY);
    }
}
