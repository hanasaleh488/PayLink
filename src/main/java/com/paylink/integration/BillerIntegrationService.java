package com.paylink.integration;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Public interface of the Biller Integration module. It turns every technical problem into a
 * BillerOperationResult and limits how many calls one biller can keep waiting, so that a slow
 * biller cannot use up all request threads and stop payments to the other billers.
 */
@Service
public class BillerIntegrationService {

    private static final Logger log = LoggerFactory.getLogger(BillerIntegrationService.class);

    private final BillerAdapterFactory adapterFactory;
    private final int maxConcurrentCalls;
    private final Map<String, Semaphore> slots = new ConcurrentHashMap<>();

    public BillerIntegrationService(BillerAdapterFactory adapterFactory,
                                    @Value("${paylink.billers.max-concurrent-calls:40}") int maxConcurrentCalls) {
        this.adapterFactory = adapterFactory;
        this.maxConcurrentCalls = maxConcurrentCalls;
    }

    public boolean supports(String billerCode) {
        return adapterFactory.hasAdapter(billerCode);
    }

    public BillInquiryResult inquireBill(String billerCode, String billReference) {
        BillerAdapter adapter = adapterFactory.getAdapter(billerCode);
        try {
            BillInquiryResult result = withSlot(billerCode, () -> adapter.inquireBill(billReference));
            if (result != null) {
                return result;
            }
        } catch (RuntimeException ex) {
            log.warn("Bill inquiry at {} failed: {}", billerCode, ex.getMessage());
        }
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "The biller is not answering. Please try again later");
    }

    public BillerOperationResult payBill(String billerCode, BillerPaymentRequest request) {
        BillerAdapter adapter = adapterFactory.getAdapter(billerCode);
        try {
            BillerOperationResult result = withSlot(billerCode, () -> adapter.payBill(request));
            // No free slot: the request was never sent, so refusing is safe.
            return result != null ? result
                    : BillerOperationResult.refused("BILLER_BUSY", "The biller is overloaded. Please try again later");
        } catch (BillerUnreachableException ex) {
            log.warn("{} cannot be reached for payment {}", billerCode, request.paymentReference());
            return BillerOperationResult.refused("BILLER_UNREACHABLE", "The biller cannot be reached at the moment");
        } catch (RuntimeException ex) {
            log.warn("No clear answer from {} for payment {}: {}",
                    billerCode, request.paymentReference(), ex.getMessage());
            return BillerOperationResult.unknown("NO_ANSWER", ex.getMessage());
        }
    }

    public BillerOperationResult queryPayment(String billerCode, String paymentReference) {
        BillerAdapter adapter = adapterFactory.getAdapter(billerCode);
        try {
            BillerOperationResult result = withSlot(billerCode, () -> adapter.queryPayment(paymentReference));
            return result != null ? result : BillerOperationResult.unknown("BILLER_BUSY", "No free connection");
        } catch (RuntimeException ex) {
            return BillerOperationResult.unknown("NO_ANSWER", ex.getMessage());
        }
    }

    public String downloadSettlementFile(String billerCode, LocalDate businessDate) {
        return adapterFactory.getAdapter(billerCode).downloadSettlementFile(businessDate);
    }

    public List<SettlementLine> parseSettlementFile(String billerCode, String content) {
        return adapterFactory.getAdapter(billerCode).parseSettlementFile(content);
    }

    /** Returns null when this biller already has too many calls waiting. */
    private <T> T withSlot(String billerCode, Supplier<T> call) {
        Semaphore semaphore = slots.computeIfAbsent(billerCode, code -> new Semaphore(maxConcurrentCalls));
        if (!semaphore.tryAcquire()) {
            log.warn("{} already has {} calls waiting", billerCode, maxConcurrentCalls);
            return null;
        }
        try {
            return call.get();
        } finally {
            semaphore.release();
        }
    }
}
