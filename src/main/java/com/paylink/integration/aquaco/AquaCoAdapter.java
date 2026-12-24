package com.paylink.integration.aquaco;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;

import com.paylink.integration.BillInquiryResult;
import com.paylink.integration.BillerAdapter;
import com.paylink.integration.BillerCallException;
import com.paylink.integration.BillerHttpClient;
import com.paylink.integration.BillerOperationResult;
import com.paylink.integration.BillerPaymentRequest;

/** AquaCo: SOAP-style XML, slow answers, its own field names and numeric status codes. */
@Component
public class AquaCoAdapter implements BillerAdapter {

    private static final String OK = "00";
    private static final String IN_PROGRESS = "10";
    private static final String UNKNOWN_TRANSACTION = "44";

    private static final Map<String, String> REASONS = Map.of(
            "04", "the consumer number is not known",
            "17", "the amount is higher than the bill",
            "21", "the bill is already paid");

    private final BillerHttpClient http;
    private final String url;

    public AquaCoAdapter(BillerHttpClient http, @Value("${paylink.billers.aquaco.url}") String url) {
        this.http = http;
        this.url = url;
    }

    @Override
    public String billerCode() {
        return "AQUACO";
    }

    @Override
    public BillInquiryResult inquireBill(String consumerNumber) {
        Document answer = call("GetBill", SoapXml.element("ConsumerNo", consumerNumber));
        String code = SoapXml.text(answer, "StatusCode");
        return OK.equals(code)
                ? BillInquiryResult.found(SoapXml.text(answer, "ConsumerName"),
                        new BigDecimal(SoapXml.text(answer, "OutstandingAmt")))
                : BillInquiryResult.notFound("AquaCo: " + reason(code));
    }

    @Override
    public BillerOperationResult payBill(BillerPaymentRequest request) {
        return toResult(call("PayBill",
                SoapXml.element("ConsumerNo", request.billReference())
                        + SoapXml.element("Amt", request.amount().toPlainString())
                        + SoapXml.element("TxnId", request.paymentReference())));
    }

    @Override
    public BillerOperationResult queryPayment(String paymentReference) {
        return toResult(call("QueryTxn", SoapXml.element("TxnId", paymentReference)));
    }

    private static BillerOperationResult toResult(Document answer) {
        String code = SoapXml.text(answer, "StatusCode");
        return switch (code) {
            case OK -> BillerOperationResult.confirmed(SoapXml.text(answer, "ReceiptNo"));
            case IN_PROGRESS -> BillerOperationResult.accepted(null);
            case UNKNOWN_TRANSACTION -> BillerOperationResult.notFound();
            default -> REASONS.containsKey(code)
                    ? BillerOperationResult.refused(code, "AquaCo refused the payment: " + reason(code))
                    // A code we do not know is not proof of a refusal, so the money stays held.
                    : BillerOperationResult.unknown(code, "AquaCo answered with an unknown code " + code);
        };
    }

    private Document call(String operation, String content) {
        BillerHttpClient.Response response = http.post(url + "/soap", SoapXml.envelope(operation, content),
                Map.of("Content-Type", "text/xml; charset=utf-8", "SOAPAction", operation));
        return SoapXml.parse(response.body());
    }

    private static String reason(String code) {
        return REASONS.getOrDefault(code, "error code " + code);
    }

    @Override
    public String downloadSettlementFile(LocalDate businessDate) {
        BillerHttpClient.Response response = http.get(url + "/settlements/" + businessDate, Map.of());
        if (response.status() != 200) {
            throw new BillerCallException("No settlement file, HTTP " + response.status());
        }
        return response.body();
    }
}
