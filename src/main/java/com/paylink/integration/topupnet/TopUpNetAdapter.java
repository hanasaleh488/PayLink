package com.paylink.integration.topupnet;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.paylink.common.Json;
import com.paylink.integration.BillInquiryResult;
import com.paylink.integration.BillerAdapter;
import com.paylink.integration.BillerCallException;
import com.paylink.integration.BillerHttpClient;
import com.paylink.integration.BillerOperationResult;
import com.paylink.integration.BillerPaymentRequest;

/** TopUpNet: answers "accepted" at once and calls TopUpNetCallbackController later. */
@Component
public class TopUpNetAdapter implements BillerAdapter {

    static final String CODE = "TOPUPNET";

    private final BillerHttpClient http;
    private final String baseUrl;
    private final String callbackUrl;

    public TopUpNetAdapter(BillerHttpClient http,
                           @Value("${paylink.billers.topupnet.url}") String baseUrl,
                           @Value("${paylink.billers.topupnet.callback-url}") String callbackUrl) {
        this.http = http;
        this.baseUrl = baseUrl;
        this.callbackUrl = callbackUrl;
    }

    @Override
    public String billerCode() {
        return CODE;
    }

    /** A top-up has no bill: the customer chooses the amount. */
    @Override
    public BillInquiryResult inquireBill(String phoneNumber) {
        return BillInquiryResult.found(phoneNumber, null);
    }

    @Override
    public BillerOperationResult payBill(BillerPaymentRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("msisdn", request.billReference());
        body.put("value", request.amount().toPlainString());
        body.put("transactionId", request.paymentReference());
        body.put("callbackUrl", callbackUrl);
        return toResult(http.post(baseUrl + "/v1/topups", Json.write(body), Map.of("Content-Type", "application/json")));
    }

    @Override
    public BillerOperationResult queryPayment(String paymentReference) {
        return toResult(http.get(baseUrl + "/v1/topups/" + paymentReference, Map.of()));
    }

    private static BillerOperationResult toResult(BillerHttpClient.Response response) {
        return response.status() == 404
                ? BillerOperationResult.notFound()
                : fromMessage(Json.readMap(response.body()));
    }

    /** Answers, status queries and callbacks all use the same message format. */
    static BillerOperationResult fromMessage(Map<String, Object> message) {
        String ticket = (String) message.get("ticket");
        return switch (String.valueOf(message.get("status"))) {
            case "success" -> BillerOperationResult.confirmed(ticket);
            case "failed" -> BillerOperationResult.refused("FAILED", "TopUpNet refused the top-up: " + message.get("reason"));
            case "accepted" -> BillerOperationResult.accepted(ticket);
            default -> BillerOperationResult.unknown("UNEXPECTED", "Unexpected answer from TopUpNet");
        };
    }

    @Override
    public String downloadSettlementFile(LocalDate businessDate) {
        BillerHttpClient.Response response = http.get(baseUrl + "/v1/settlements/" + businessDate, Map.of());
        if (response.status() != 200) {
            throw new BillerCallException("No settlement file, HTTP " + response.status());
        }
        return response.body();
    }
}
