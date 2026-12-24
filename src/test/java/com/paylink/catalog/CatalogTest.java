package com.paylink.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.server.ResponseStatusException;

import com.paylink.catalog.dto.CreateBillerRequest;
import com.paylink.catalog.dto.ServiceRequest;
import com.paylink.catalog.dto.UpdateBillerRequest;
import com.paylink.common.exception.DuplicateResourceException;
import com.paylink.common.exception.ResourceNotFoundException;
import com.paylink.support.IntegrationTest;

class CatalogTest extends IntegrationTest {

    @Autowired
    private BillerCatalogService catalog;

    @AfterEach
    void removeTestBiller() {
        jdbc.update("delete from services where biller_id in (select biller_id from billers where code = 'GASCO')");
        jdbc.update("delete from billers where code = 'GASCO'");
    }

    @Test
    void adminAddsAndDisablesABiller() {
        Biller biller = catalog.createBiller(new CreateBillerRequest("GASCO", "GasCo"), "admin");
        BillerService service = catalog.createService(biller.getBillerId(), gas("5.00", "500.00", "[0-9]{8}"), "admin");

        assertEquals("GASCO", catalog.getPayableService(service.getServiceId(), "12345678").billerCode());
        assertThrows(ResponseStatusException.class, () -> catalog.getPayableService(service.getServiceId(), "123"));

        catalog.updateBiller(biller.getBillerId(), new UpdateBillerRequest("GasCo", ActiveStatus.DISABLED), "admin");
        assertThrows(ResponseStatusException.class, () -> catalog.getPayableService(service.getServiceId(), "12345678"));
    }

    @Test
    void refusesDuplicatesAndInvalidServices() {
        Biller biller = catalog.createBiller(new CreateBillerRequest("GASCO", "GasCo"), "admin");
        Long id = biller.getBillerId();
        BillerService service = catalog.createService(id, gas("5.00", "500.00", "[0-9]{8}"), "admin");

        assertThrows(DuplicateResourceException.class,
                () -> catalog.createBiller(new CreateBillerRequest("GASCO", "Other"), "admin"));
        assertThrows(DuplicateResourceException.class,
                () -> catalog.updateBiller(id, new UpdateBillerRequest("ElectroCo", ActiveStatus.ACTIVE), "admin"));
        assertThrows(DuplicateResourceException.class,
                () -> catalog.createService(id, gas("5.00", "500.00", "[0-9]{8}"), "admin"));
        assertThrows(ResponseStatusException.class,
                () -> catalog.updateService(service.getServiceId(), gas("500.00", "5.00", "[0-9]{8}"), "admin"));
        assertThrows(ResponseStatusException.class,
                () -> catalog.updateService(service.getServiceId(), gas("5.00", "500.00", "[0-9"), "admin"));
        assertThrows(ResourceNotFoundException.class, () -> catalog.getServiceById(-1L));

        assertEquals(money("900.00"),
                catalog.updateService(service.getServiceId(), gas("5.00", "900.00", "[0-9]{8}"), "admin").getMaxAmount());
    }

    private static ServiceRequest gas(String min, String max, String pattern) {
        return new ServiceRequest("Gas bill", "GAS", "Gas meter", pattern,
                new BigDecimal(min), new BigDecimal(max), ActiveStatus.ACTIVE);
    }
}
