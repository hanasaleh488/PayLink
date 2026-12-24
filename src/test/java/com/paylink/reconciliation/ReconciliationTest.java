package com.paylink.reconciliation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.server.ResponseStatusException;

import com.paylink.accounts.User;
import com.paylink.mockbillers.MockBillerServer.Mode;
import com.paylink.payment.Payment;
import com.paylink.payment.PaymentStatus;
import com.paylink.support.IntegrationTest;

class ReconciliationTest extends IntegrationTest {

    private static final String HEADER = "reference,biller_reference,amount\n";

    @Autowired
    private SettlementIntakeService intake;
    @Autowired
    private NightlySettlementJob nightlyJob;

    private User sara;
    private LocalDate day;

    @BeforeEach
    void noonTomorrow() {
        sara = newCustomer("5000.00");
        moveClockTo(LocalDate.now(clock).plusDays(1).atTime(12, 0).atZone(clock.getZone()));
        day = LocalDate.now(clock);
    }

    @Test
    void matchesPaymentsThatBothSidesHave() {
        Payment payment = pay(sara, "WATER", "180.00", "k1");
        // The mock dates its payments with the real clock, so the file is written here by hand.
        nextNight();
        assertEquals(Map.of(payment.getReference(), ReconciliationResult.MATCHED),
                reconcile("AQUACO", line(payment, "180.00")));
    }

    @Test
    void nightlyJobFetchesOneFilePerConnectedBiller() {
        nextNight();
        nightlyJob.fetchYesterday();
        nightlyJob.fetchYesterday(); // nothing is fetched twice

        assertEquals(3, intake.getLatestFiles().size());
    }

    @Test
    void fileProvesThatAnUnknownPaymentWasPaid() {
        Payment payment = unknownPayment("k1");
        nextNight();

        assertEquals(ReconciliationResult.RESOLVED_AS_COMPLETED,
                reconcile("ELECTROCO", line(payment, "35000")).get(payment.getReference()));
        assertEquals(PaymentStatus.COMPLETED, paymentService.getById(payment.getPaymentId()).getStatus());
        assertEquals(money("4647.50"), balance(sara).available());
    }

    @Test
    void unknownPaymentThatIsNotInTheFileIsRefunded() {
        Payment payment = unknownPayment("k1");
        nextNight();

        assertEquals(ReconciliationResult.RESOLVED_AS_FAILED, reconcile("ELECTROCO", "").get(payment.getReference()));
        assertEquals(PaymentStatus.REFUNDED, paymentService.getById(payment.getPaymentId()).getStatus());
        assertEquals(money("5000.00"), balance(sara).available());
    }

    /** A file from the middle of the day is no proof that a payment is missing. */
    @Test
    void incompleteFileNeverRefunds() {
        Payment payment = unknownPayment("k1");

        assertEquals(ReconciliationResult.WAITING_FOR_NEXT_FILE,
                reconcile("ELECTROCO", "").get(payment.getReference()));
        assertEquals(PaymentStatus.UNKNOWN, paymentService.getById(payment.getPaymentId()).getStatus());

        nextNight();
        nightlyJob.fetchYesterday(); // the complete file is still fetched and decides
        outboxRelay.publishDueEvents();
        assertEquals(PaymentStatus.REFUNDED, paymentService.getById(payment.getPaymentId()).getStatus());
    }

    /** Sent at 23:50, so the biller may list it in the file of the next day. */
    @Test
    void paymentJustBeforeMidnightIsDecidedOneDayLater() {
        moveClockTo(day.atTime(23, 50).atZone(clock.getZone()));
        Payment payment = unknownPayment("k1");

        nextNight();
        assertEquals(ReconciliationResult.WAITING_FOR_NEXT_FILE,
                reconcile("ELECTROCO", "").get(payment.getReference()));

        day = day.plusDays(1);
        nextNight();
        assertEquals(ReconciliationResult.RESOLVED_AS_COMPLETED,
                reconcile("ELECTROCO", line(payment, "35000")).get(payment.getReference()));
    }

    @Test
    void differencesAreReportedForReview() {
        Payment charged = pay(sara, "WATER", "100.00", "k1");
        Payment otherAmount = pay(sara, "WATER", "50.00", "k2");
        Payment twice = pay(sara, "WATER", "60.00", "k3");
        nextNight();

        SettlementFile file = intake.receive("AQUACO", day, HEADER + line(otherAmount, "55.00")
                + line(twice, "60.00") + line(twice, "60.00") + "PL-NOBODY,R-1,10.00\n", "support");
        outboxRelay.publishDueEvents();

        Map<ReconciliationResult, String> byResult = intake.getRecords(file.getSettlementFileId()).stream()
                .collect(Collectors.toMap(ReconciliationRecord::getResult, ReconciliationRecord::getPaymentReference));
        assertEquals(Map.of(
                ReconciliationResult.MISSING_AT_BILLER, charged.getReference(),
                ReconciliationResult.AMOUNT_MISMATCH, otherAmount.getReference(),
                ReconciliationResult.MATCHED, twice.getReference(),
                ReconciliationResult.DUPLICATE_IN_FILE, twice.getReference(),
                ReconciliationResult.UNKNOWN_REFERENCE, "PL-NOBODY"), byResult);
        assertEquals(PaymentStatus.COMPLETED, paymentService.getById(charged.getPaymentId()).getStatus());
    }

    @Test
    void refusesInvalidFiles() {
        assertThrows(ResponseStatusException.class, () -> intake.receive("AQUACO", day, "hello", "support"));
        assertThrows(ResponseStatusException.class, () -> intake.receive("AQUACO", day.plusDays(1), HEADER, "support"));
        assertThrows(ResponseStatusException.class, () -> intake.receive("NETCO", day, HEADER, "support"));
    }

    // ---------- Helpers ----------

    private Payment unknownPayment(String key) {
        MOCKS.setMode("ELECTROCO", Mode.DOWN, 0);
        Payment payment = pay(sara, "ELECTRICITY", "350.00", key);
        assertEquals(PaymentStatus.UNKNOWN, payment.getStatus());
        MOCKS.setMode("ELECTROCO", Mode.OK, 0);
        return payment;
    }

    private Map<String, ReconciliationResult> reconcile(String biller, String lines) {
        SettlementFile file = intake.receive(biller, day, HEADER + lines, "support");
        outboxRelay.publishDueEvents();
        return intake.getRecords(file.getSettlementFileId()).stream()
                .collect(Collectors.toMap(ReconciliationRecord::getPaymentReference, ReconciliationRecord::getResult));
    }

    private static String line(Payment payment, String amount) {
        return payment.getReference() + ",R-1," + amount + "\n";
    }

    private void nextNight() {
        moveClockTo(day.plusDays(1).atTime(2, 0).atZone(clock.getZone()));
    }

    private void moveClockTo(ZonedDateTime target) {
        clock.advance(Duration.between(clock.instant(), target.toInstant()));
    }
}
