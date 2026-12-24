package com.paylink.fees;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.paylink.audit.AuditService;
import com.paylink.catalog.BillerCatalogService;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

@Service
public class FeeAdminService {

    public record FeeRuleRequest(
            @NotNull FeeType feeType,
            @NotNull @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal feeValue,
            @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal minFee,
            @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal maxAmount) {
    }

    private final FeeRuleRepository feeRuleRepository;
    private final PromotionRepository promotionRepository;
    private final BillerCatalogService catalogService;
    private final AuditService auditService;

    public FeeAdminService(FeeRuleRepository feeRuleRepository, PromotionRepository promotionRepository,
                           BillerCatalogService catalogService, AuditService auditService) {
        this.feeRuleRepository = feeRuleRepository;
        this.promotionRepository = promotionRepository;
        this.catalogService = catalogService;
        this.auditService = auditService;
    }

    public List<FeeRule> getRules(Long serviceId) {
        return feeRuleRepository.findByServiceIdOrderByFeeRuleIdAsc(serviceId);
    }

    /** Replaces all rules of the service in one step, so the service is never without a rule. */
    @Transactional
    public List<FeeRule> replaceRules(Long serviceId, List<FeeRuleRequest> requests, String admin) {
        catalogService.getServiceById(serviceId);
        validate(requests);

        feeRuleRepository.deleteAll(feeRuleRepository.findByServiceIdOrderByFeeRuleIdAsc(serviceId));
        List<FeeRule> saved = requests.stream()
                .map(request -> feeRuleRepository.save(new FeeRule(serviceId, request.feeType(),
                        request.feeValue(), request.minFee(), request.maxAmount())))
                .toList();
        auditService.recordAction(admin, "FEE_RULES_CHANGED", "SERVICE", String.valueOf(serviceId), requests.toString());
        return saved;
    }

    private static void validate(List<FeeRuleRequest> requests) {
        boolean tiered = !requests.isEmpty() && requests.get(0).feeType() == FeeType.TIERED;
        long openTiers = requests.stream().filter(request -> request.maxAmount() == null).count();
        boolean sameType = requests.stream().map(FeeRuleRequest::feeType).distinct().count() == 1;

        if (!sameType || openTiers != 1 || (!tiered && requests.size() != 1)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Send one FIXED or PERCENTAGE rule without maxAmount, "
                            + "or several TIERED rules of which exactly one has no maxAmount");
        }
    }

    public List<Promotion> getPromotions() {
        return promotionRepository.findAll();
    }

    @Transactional
    public Promotion createPromotion(Long billerId, LocalDate start, LocalDate end, String admin) {
        catalogService.getBillerById(billerId);
        if (end.isBefore(start)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "endDate must not be before startDate");
        }
        // The brief allows one chosen biller per promotion period.
        if (promotionRepository.findAll().stream().anyMatch(promotion -> promotion.overlaps(start, end))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Another promotion is active in this period");
        }
        Promotion promotion = promotionRepository.save(new Promotion(billerId, start, end));
        auditService.recordAction(admin, "PROMOTION_CREATED", "BILLER", String.valueOf(billerId), start + " to " + end);
        return promotion;
    }

    @Transactional
    public void deletePromotion(Long promotionId, String admin) {
        promotionRepository.findById(promotionId).ifPresent(promotion -> {
            promotionRepository.delete(promotion);
            auditService.recordAction(admin, "PROMOTION_DELETED", "BILLER",
                    String.valueOf(promotion.getBillerId()), "Promotion " + promotionId);
        });
    }
}
