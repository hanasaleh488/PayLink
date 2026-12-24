package com.paylink.integration.electroco;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.paylink.common.Json;
import com.paylink.integration.BillInquiryResult;
import com.paylink.integration.BillerAdapter;
import com.paylink.integration.BillerCallException;
import com.paylink.integration.BillerHttpClient;
import com.paylink.integration.BillerOperationResult;
import com.paylink.integration.BillerPaymentRequest;

/** ElectroCo API version 1: plain JSON, amounts in pounds. */
@Component
@ConditionalOnProperty(name = "paylink.billers.electroco.api-version", havingValue = "v1")
public class ElectroCoV1Adapter implements BillerAdapter {

    private static final Map<String, String> JSON = Map.of("Content-Type", "application/json");

    private final BillerHttpClient http;
    private final String baseUrl;

    public ElectroCoV1Adapter(BillerHttpClient http, @Value("${paylink.billers.electroco.url}") String baseUrl) {
        this.http = http;
        this.baseUrl = baseUrl + "/v1";
    }

    @Override
    public String billerCode() {
        return "ELECTROCO";
    }

    @Override
    public BillInquiryResult inquireBill(String meterNumber) {
        BillerHttpClient.Response response = http.get(baseUrl + "/bills/" + meterNumber, Map.of());
        if (response.status() == 404) {
            return BillInquiryResult.notFound("Unknown meter number");
        }
        Map<String, Object> bill = Json.readMap(response.body());
        return BillInquiryResult.found((String) bill.get("customerName"),
                new BigDecimal(bill.get("amount").toString()));
    }

    @Override
    public BillerOperationResult payBill(BillerPaymentRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("meterNumber", request.billReference());
        body.put("amount", request.amount().toPlainString());
        body.put("reference", request.paymentReference());
        return toResult(http.post(baseUrl + "/payments", Json.write(body), JSON));
    }

    @Override
    public BillerOperationResult queryPayment(String paymentReference) {
        return toResult(http.get(baseUrl + "/payments/" + paymentReference, Map.of()));
    }

    private static BillerOperationResult toResult(BillerHttpClient.Response response) {
        if (response.status() == 404) {
            return BillerOperationResult.notFound();
        }
        Map<String, Object> body = Json.readMap(response.body());
        if ("PAID".equals(body.get("status"))) {
            return BillerOperationResult.confirmed((String) body.get("receipt"));
        }
        if ("REFUSED".equals(body.get("status"))) {
            return BillerOperationResult.refused(String.valueOf(body.get("errorCode")),
                    "ElectroCo refused the payment: " + body.get("message"));
        }
        return BillerOperationResult.unknown("UNEXPECTED", "Unexpected answer, HTTP " + response.status());
    }

    @Override
    public String downloadSettlementFile(LocalDate businessDate) {
        BillerHttpClient.Response response = http.get(baseUrl + "/settlements/" + businessDate, Map.of());
        if (response.status() != 200) {
            throw new BillerCallException("No settlement file, HTTP " + response.status());
        }
        return response.body();
    }
}
