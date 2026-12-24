package com.paylink.catalog;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.paylink.catalog.dto.CreateBillerRequest;
import com.paylink.catalog.dto.ServiceRequest;
import com.paylink.catalog.dto.UpdateBillerRequest;

import jakarta.validation.Valid;

/** Reading is open to every logged-in user; SecurityConfig limits changes to admins. */
@RestController
@RequestMapping("/api/billers")
public class BillerController {

    private final BillerCatalogService catalogService;

    public BillerController(BillerCatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping
    public List<Biller> getAllBillers() {
        return catalogService.getAllBillers();
    }

    @GetMapping("/{billerId}")
    public Biller getBillerById(@PathVariable("billerId") Long billerId) {
        return catalogService.getBillerById(billerId);
    }

    @GetMapping("/{billerId}/services")
    public List<BillerService> getServicesByBillerId(@PathVariable("billerId") Long billerId) {
        return catalogService.getServicesByBillerId(billerId);
    }

    @GetMapping("/services/{serviceId}")
    public BillerService getServiceById(@PathVariable("serviceId") Long serviceId) {
        return catalogService.getServiceById(serviceId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Biller createBiller(@Valid @RequestBody CreateBillerRequest request, Authentication authentication) {
        return catalogService.createBiller(request, authentication.getName());
    }

    @PutMapping("/{billerId}")
    public Biller updateBiller(
            @PathVariable("billerId") Long billerId,
            @Valid @RequestBody UpdateBillerRequest request,
            Authentication authentication) {
        return catalogService.updateBiller(billerId, request, authentication.getName());
    }

    @PostMapping("/{billerId}/services")
    @ResponseStatus(HttpStatus.CREATED)
    public BillerService createService(
            @PathVariable("billerId") Long billerId,
            @Valid @RequestBody ServiceRequest request,
            Authentication authentication) {
        return catalogService.createService(billerId, request, authentication.getName());
    }

    @PutMapping("/services/{serviceId}")
    public BillerService updateService(
            @PathVariable("serviceId") Long serviceId,
            @Valid @RequestBody ServiceRequest request,
            Authentication authentication) {
        return catalogService.updateService(serviceId, request, authentication.getName());
    }
}
