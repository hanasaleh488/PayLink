package com.paylink.reporting;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Read-only totals for the admin (FR-28). Plain SQL is clearer than entities for a report. */
@Service
public class DailyReportService {

    public record DailyReport(LocalDate date, Long completedPayments, BigDecimal paidToBillers, BigDecimal feesEarned,
                              BigDecimal commissionsPaid, List<Map<String, Object>> perBiller) {
    }

    private final JdbcTemplate jdbc;
    private final Clock clock;

    public DailyReportService(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public DailyReport getReport(LocalDate date) {
        LocalDate day = date == null ? LocalDate.now(clock) : date;
        Timestamp from = Timestamp.from(day.atStartOfDay(clock.getZone()).toInstant());
        Timestamp to = Timestamp.from(day.plusDays(1).atStartOfDay(clock.getZone()).toInstant());

        String completed = " from payments where status = 'COMPLETED' and created_at >= ? and created_at < ?";
        return new DailyReport(day,
                jdbc.queryForObject("select count(*)" + completed, Long.class, from, to),
                jdbc.queryForObject("select coalesce(sum(amount), 0.00)" + completed, BigDecimal.class, from, to),
                jdbc.queryForObject("select coalesce(sum(fee), 0.00)" + completed, BigDecimal.class, from, to),
                jdbc.queryForObject("select coalesce(sum(c.commission_amount), 0.00) from commissions c "
                        + "join payments p on p.payment_id = c.payment_id "
                        + "where p.created_at >= ? and p.created_at < ?", BigDecimal.class, from, to),
                jdbc.queryForList("select b.code as biller, count(p.payment_id) as payments, "
                        + "count(p.payment_id) filter (where p.status = 'COMPLETED') as completed, "
                        + "count(p.payment_id) filter (where p.status in ('FAILED', 'REFUNDED')) as failed, "
                        + "count(p.payment_id) filter (where p.status in ('SENT_TO_BILLER', 'UNKNOWN')) as open "
                        + "from billers b left join payments p on p.biller_id = b.biller_id "
                        + "and p.created_at >= ? and p.created_at < ? group by b.code order by b.code", from, to));
    }
}
