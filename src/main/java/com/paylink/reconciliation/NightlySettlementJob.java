package com.paylink.reconciliation;

import java.time.Clock;
import java.time.LocalDate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.paylink.catalog.Biller;
import com.paylink.catalog.BillerCatalogService;
import com.paylink.integration.BillerIntegrationService;

/** Fetches yesterday's settlement file from every biller. */
@Component
@ConditionalOnProperty(name = "paylink.workers.reconciliation", havingValue = "true", matchIfMissing = true)
public class NightlySettlementJob {

    private static final Logger log = LoggerFactory.getLogger(NightlySettlementJob.class);

    private final BillerCatalogService catalogService;
    private final BillerIntegrationService billerIntegration;
    private final SettlementIntakeService intakeService;
    private final Clock clock;

    public NightlySettlementJob(BillerCatalogService catalogService, BillerIntegrationService billerIntegration,
                                SettlementIntakeService intakeService, Clock clock) {
        this.catalogService = catalogService;
        this.billerIntegration = billerIntegration;
        this.intakeService = intakeService;
        this.clock = clock;
    }

    /** Runs every hour from 02:00 to 06:00, so a biller that is down at 02:00 gets more chances. */
    @Scheduled(cron = "0 0 2-6 * * *", zone = "${paylink.time-zone:Africa/Cairo}")
    public void fetchYesterday() {
        fetch(LocalDate.now(clock).minusDays(1));
    }

    void fetch(LocalDate businessDate) {
        // Disabled billers are included, because they may still have open payments.
        for (Biller biller : catalogService.getAllBillers()) {
            String code = biller.getCode();
            if (!billerIntegration.supports(code) || intakeService.isCompleteFileReceived(code, businessDate)) {
                continue;
            }
            try {
                String content = billerIntegration.downloadSettlementFile(code, businessDate);
                intakeService.receive(code, businessDate, content, "nightly-job");
            } catch (RuntimeException ex) {
                log.warn("Settlement file of {} for {} could not be fetched: {}", code, businessDate, ex.getMessage());
            }
        }
    }
}
