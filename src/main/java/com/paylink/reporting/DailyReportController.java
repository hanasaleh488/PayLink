package com.paylink.reporting;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/reports/daily")
public class DailyReportController {

    private final DailyReportService reportService;

    public DailyReportController(DailyReportService reportService) {
        this.reportService = reportService;
    }

    /** Without a date the report is about today. */
    @GetMapping
    public DailyReportService.DailyReport getDailyReport(
            @RequestParam(name = "date", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return reportService.getReport(date);
    }
}
