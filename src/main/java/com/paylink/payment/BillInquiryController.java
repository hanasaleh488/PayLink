package com.paylink.payment;

import java.math.BigDecimal;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.paylink.catalog.BillerCatalogService;
import com.paylink.catalog.PayableService;
import com.paylink.common.exception.ResourceNotFoundException;
import com.paylink.fees.FeeCalculationService;
import com.paylink.integration.BillInquiryResult;
import com.paylink.integration.BillerIntegrationService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Shows amount, fee and total before the customer pays (FR-8). */
@RestController
@RequestMapping("/api/bills")
public class BillInquiryController {

    /** amount is only needed for services without a bill, such as mobile top-up. */
    public record BillInquiryRequest(
            @NotNull Long serviceId,
            @NotBlank @Size(max = 100) String billReference,
            @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount) {
    }

    public record BillQuote(String billerName, String customerName, String billReference,
                            BigDecimal amount, BigDecimal fee, BigDecimal total) {
    }

    private final BillerCatalogService catalogService;
    private final BillerIntegrationService billerIntegration;
    private final FeeCalculationService feeService;

    public BillInquiryController(BillerCatalogService catalogService, BillerIntegrationService billerIntegration,
                                 FeeCalculationService feeService) {
        this.catalogService = catalogService;
        this.billerIntegration = billerIntegration;
        this.feeService = feeService;
    }

    @PostMapping("/inquiry")
    public BillQuote inquire(@Valid @RequestBody BillInquiryRequest request) {
        String billReference = request.billReference().trim();
        PayableService service = catalogService.getPayableService(request.serviceId(), billReference);
        if (!billerIntegration.supports(service.billerCode())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This biller is not connected yet");
        }

        BillInquiryResult bill = billerIntegration.inquireBill(service.billerCode(), billReference);
        if (!bill.found()) {
            throw new ResourceNotFoundException(bill.message());
        }

        BigDecimal amount = bill.amountDue() != null ? bill.amountDue() : request.amount();
        if (amount == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "amount is required for this service");
        }
        BigDecimal fee = feeService.calculateFee(service.billerId(), service.serviceId(), amount);
        return new BillQuote(service.billerName(), bill.customerName(), billReference, amount, fee, amount.add(fee));
    }
}
