package com.paylink.reconciliation;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.paylink.integration.BillerIntegrationService;

@RestController
@RequestMapping("/api/support/reconciliation")
public class ReconciliationController {

    public record FileSummary(Long reportId, String billerCode, LocalDate businessDate, String status, String uploadedBy) {

        static FileSummary from(SettlementFile file) {
            return new FileSummary(file.getSettlementFileId(), file.getBillerCode(), file.getBusinessDate(),
                    file.getStatus().name(), file.getUploadedBy());
        }
    }

    public record Report(FileSummary file, Map<String, Long> totals, long needsReview, List<ReconciliationRecord> records) {
    }

    private final SettlementIntakeService intakeService;
    private final BillerIntegrationService billerIntegration;

    public ReconciliationController(SettlementIntakeService intakeService, BillerIntegrationService billerIntegration) {
        this.intakeService = intakeService;
        this.billerIntegration = billerIntegration;
    }

    /** Uploads a CSV file as the request body. The comparison runs in the background. */
    @PostMapping(value = "/{billerCode}/{date}", consumes = {MediaType.TEXT_PLAIN_VALUE, "text/csv"})
    @ResponseStatus(HttpStatus.ACCEPTED)
    public FileSummary upload(@PathVariable("billerCode") String billerCode,
                              @PathVariable("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                              @RequestBody String content, Authentication authentication) {
        return FileSummary.from(intakeService.receive(billerCode, date, content, authentication.getName()));
    }

    /** Downloads the file from the biller now, instead of waiting for the night. */
    @PostMapping("/{billerCode}/fetch")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public FileSummary fetch(@PathVariable("billerCode") String billerCode,
                             @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                             Authentication authentication) {
        String content = billerIntegration.downloadSettlementFile(billerCode, date);
        return FileSummary.from(intakeService.receive(billerCode, date, content, authentication.getName()));
    }

    @GetMapping
    public List<FileSummary> getReports() {
        return intakeService.getLatestFiles().stream().map(FileSummary::from).toList();
    }

    @GetMapping("/{reportId}")
    public Report getReport(@PathVariable("reportId") Long reportId) {
        FileSummary file = FileSummary.from(intakeService.getFile(reportId));
        List<ReconciliationRecord> records = intakeService.getRecords(reportId);
        Map<String, Long> totals = records.stream()
                .collect(Collectors.groupingBy(row -> row.getResult().name(), TreeMap::new, Collectors.counting()));
        return new Report(file, totals, records.stream().filter(ReconciliationRecord::isNeedsReview).count(), records);
    }
}
