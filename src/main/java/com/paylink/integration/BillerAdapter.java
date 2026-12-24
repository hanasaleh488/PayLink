package com.paylink.integration;

import java.time.LocalDate;
import java.util.List;

/**
 * Adapter pattern: hides one biller's protocol, field names, units and error codes.
 *
 * To add a biller, write one class that implements this interface, mark it @Component,
 * and add the biller to the catalog. Nothing else in PayLink changes.
 *
 * Adapters may throw BillerUnreachableException (the request was certainly not delivered)
 * or any other RuntimeException (we do not know whether the biller received it).
 */
public interface BillerAdapter {

    /** Must match billers.code in the catalog. */
    String billerCode();

    BillInquiryResult inquireBill(String billReference);

    BillerOperationResult payBill(BillerPaymentRequest request);

    /** Asks what happened to a payment that was sent earlier. Never sends money. */
    BillerOperationResult queryPayment(String paymentReference);

    /** Downloads the biller's settlement file for one day, as text. */
    String downloadSettlementFile(LocalDate businessDate);

    /** Turns the file into lines with amounts in EGP. Throws IllegalArgumentException if it is malformed. */
    default List<SettlementLine> parseSettlementFile(String content) {
        return SettlementCsv.parse(content);
    }
}
