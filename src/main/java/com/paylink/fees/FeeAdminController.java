package com.paylink.fees;

import java.time.LocalDate;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.paylink.fees.FeeAdminService.FeeRuleRequest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

@RestController
@RequestMapping("/api/admin")
public class FeeAdminController {

    public record ReplaceRulesRequest(@NotEmpty List<@Valid FeeRuleRequest> rules) {
    }

    public record PromotionRequest(@NotNull Long billerId, @NotNull LocalDate startDate, @NotNull LocalDate endDate) {
    }

    private final FeeAdminService feeAdminService;

    public FeeAdminController(FeeAdminService feeAdminService) {
        this.feeAdminService = feeAdminService;
    }

    @GetMapping("/services/{serviceId}/fee-rules")
    public List<FeeRule> getFeeRules(@PathVariable("serviceId") Long serviceId) {
        return feeAdminService.getRules(serviceId);
    }

    @PutMapping("/services/{serviceId}/fee-rules")
    public List<FeeRule> replaceFeeRules(
            @PathVariable("serviceId") Long serviceId,
            @Valid @RequestBody ReplaceRulesRequest request,
            Authentication authentication) {
        return feeAdminService.replaceRules(serviceId, request.rules(), authentication.getName());
    }

    @GetMapping("/promotions")
    public List<Promotion> getPromotions() {
        return feeAdminService.getPromotions();
    }

    @PostMapping("/promotions")
    @ResponseStatus(HttpStatus.CREATED)
    public Promotion createPromotion(@Valid @RequestBody PromotionRequest request, Authentication authentication) {
        return feeAdminService.createPromotion(request.billerId(), request.startDate(), request.endDate(),
                authentication.getName());
    }

    @DeleteMapping("/promotions/{promotionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePromotion(@PathVariable("promotionId") Long promotionId, Authentication authentication) {
        feeAdminService.deletePromotion(promotionId, authentication.getName());
    }
}
