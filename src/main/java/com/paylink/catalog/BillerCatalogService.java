package com.paylink.catalog;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.paylink.audit.AuditService;
import com.paylink.catalog.dto.CreateBillerRequest;
import com.paylink.catalog.dto.ServiceRequest;
import com.paylink.catalog.dto.UpdateBillerRequest;
import com.paylink.common.exception.DuplicateResourceException;
import com.paylink.common.exception.ResourceNotFoundException;

@Service
public class BillerCatalogService {

    private final BillerRepository billerRepository;
    private final BillerServiceRepository serviceRepository;
    private final AuditService auditService;

    public BillerCatalogService(BillerRepository billerRepository,
                                BillerServiceRepository serviceRepository,
                                AuditService auditService) {
        this.billerRepository = billerRepository;
        this.serviceRepository = serviceRepository;
        this.auditService = auditService;
    }

    // ---------- Reading ----------

    public List<Biller> getAllBillers() {
        return billerRepository.findAll();
    }

    public List<Biller> getActiveBillers() {
        return billerRepository.findByStatus(ActiveStatus.ACTIVE);
    }

    public Biller getBillerById(Long billerId) {
        return billerRepository.findById(billerId)
                .orElseThrow(() -> new ResourceNotFoundException("Biller not found"));
    }

    public Biller getBillerByCode(String code) {
        return billerRepository.findByCode(code)
                .orElseThrow(() -> new ResourceNotFoundException("Biller not found"));
    }

    public List<BillerService> getServicesByBillerId(Long billerId) {
        getBillerById(billerId);
        return serviceRepository.findByBillerIdOrderByServiceIdAsc(billerId);
    }

    public BillerService getServiceById(Long serviceId) {
        return serviceRepository.findById(serviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Service not found"));
    }

    /** The service, only if it can be paid now and the typed reference has the right format. */
    public PayableService getPayableService(Long serviceId, String billReference) {
        BillerService service = getServiceById(serviceId);
        Biller biller = getBillerById(service.getBillerId());

        if (biller.getStatus() != ActiveStatus.ACTIVE || service.getStatus() != ActiveStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This service is not available at the moment");
        }
        if (!billReference.matches(service.getInputPattern())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid " + service.getInputLabel());
        }
        return new PayableService(serviceId, biller.getBillerId(), biller.getCode(), biller.getName(),
                service.getName(), service.getInputLabel(), service.getInputPattern(),
                service.getMinAmount(), service.getMaxAmount());
    }

    // ---------- Administration ----------

    @Transactional
    public Biller createBiller(CreateBillerRequest request, String admin) {
        String name = request.name().trim();
        if (billerRepository.findByCode(request.code()).isPresent()
                || billerRepository.findByName(name).isPresent()) {
            throw new DuplicateResourceException("Biller already exists");
        }
        Biller biller = billerRepository.save(new Biller(request.code(), name));
        audit(admin, "BILLER_CREATED", "BILLER", biller.getBillerId(), biller.getCode());
        return biller;
    }

    @Transactional
    public Biller updateBiller(Long billerId, UpdateBillerRequest request, String admin) {
        Biller biller = getBillerById(billerId);
        String name = request.name().trim();
        Optional<Biller> sameName = billerRepository.findByName(name);
        if (sameName.isPresent() && !sameName.get().getBillerId().equals(billerId)) {
            throw new DuplicateResourceException("Biller already exists");
        }
        biller.update(name, request.status());
        audit(admin, "BILLER_UPDATED", "BILLER", billerId, name + ", " + request.status());
        return billerRepository.save(biller);
    }

    @Transactional
    public BillerService createService(Long billerId, ServiceRequest request, String admin) {
        getBillerById(billerId);
        validate(billerId, null, request);
        BillerService service = serviceRepository.save(new BillerService(billerId, request));
        audit(admin, "SERVICE_CREATED", "SERVICE", service.getServiceId(), service.getName());
        return service;
    }

    @Transactional
    public BillerService updateService(Long serviceId, ServiceRequest request, String admin) {
        BillerService service = getServiceById(serviceId);
        validate(service.getBillerId(), serviceId, request);
        service.update(request);
        audit(admin, "SERVICE_UPDATED", "SERVICE", serviceId, service.getName() + ", " + request.status());
        return serviceRepository.save(service);
    }

    private void validate(Long billerId, Long ownServiceId, ServiceRequest request) {
        if (request.maxAmount().compareTo(request.minAmount()) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "maxAmount must not be below minAmount");
        }
        try {
            Pattern.compile(request.inputPattern());
        } catch (PatternSyntaxException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "inputPattern is not a valid regular expression");
        }
        serviceRepository.findByBillerIdAndName(billerId, request.name().trim())
                .filter(other -> !other.getServiceId().equals(ownServiceId))
                .ifPresent(other -> {
                    throw new DuplicateResourceException("Service already exists for this biller");
                });
    }

    private void audit(String admin, String action, String entityType, Long id, String detail) {
        auditService.recordAction(admin, action, entityType, String.valueOf(id), detail);
    }
}
