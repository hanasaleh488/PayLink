package com.paylink.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.server.ResponseStatusException;

import com.paylink.accounts.User;
import com.paylink.fraud.FraudBlockService;
import com.paylink.integration.BillerOperationResult;
import com.paylink.mockbillers.MockBillerServer.Mode;
import com.paylink.payment.refund.RefundRequest;
import com.paylink.payment.refund.RefundService;
import com.paylink.payment.retry.PaymentRecoveryJob;
import com.paylink.support.IntegrationTest;

class PaymentFlowTest extends IntegrationTest {

    @Autowired
    private PaymentRecoveryJob recoveryJob;
    @Autowired
    private PaymentLifecycle lifecycle;
    @Autowired
    private RefundService refundService;
    @Autowired
    private FraudBlockService blockService;

    @Test
    void successfulPaymentIsChargedAndBalanced() {
        User sara = newCustomer("1000.00");

        Payment payment = pay(sara, "ELECTRICITY", "350.00", "k1");

        assertEquals(PaymentStatus.COMPLETED, payment.getStatus());
        assertNotNull(payment.getBillerReference());
        assertEquals(money("647.50"), balance(sara).available());
        assertEquals(money("350.00"), systemBalance("BILLER_CLEARING"));
        assertEquals(money("2.50"), systemBalance("FEE_INCOME"));
        assertBooksAreBalanced();
    }

    @Test
    void agentPaysFromOwnWalletAndEarnsCommission() {
        User sara = newCustomer(null);
        User agent = newAgent("500.00");

        Payment payment = paymentService.pay(command(sara, agent, "ELECTRICITY", "350.00", "k1"));

        assertEquals(PaymentStatus.COMPLETED, payment.getStatus());
        assertEquals(money("148.50"), balance(agent).available()); // 500 - 352.50 + 40% of 2.50
        assertEquals(money("0.00"), balance(sara).available());
        assertEquals(money("1.50"), systemBalance("FEE_INCOME"));
        assertBooksAreBalanced();
    }

    // ---------- UNKNOWN payments ----------

    @Test
    void unknownPaymentIsCompletedByRequery() {
        User sara = newCustomer("1000.00");
        Payment payment = payAndLoseAnswer(sara, Mode.SLOW);
        MOCKS.setMode("ELECTROCO", Mode.OK, 0);

        recoveryJob.run(); // too early, the first re-query is after 1 minute
        assertEquals(PaymentStatus.UNKNOWN, reload(payment).getStatus());

        clock.advance(Duration.ofSeconds(61));
        recoveryJob.run();

        assertEquals(PaymentStatus.COMPLETED, reload(payment).getStatus());
        assertEquals(money("647.50"), balance(sara).available());
        assertEquals(money("0.00"), balance(sara).held());
        assertEquals(1, MOCKS.requestsFor(payment.getReference()), "a re-query must never pay again");
    }

    @Test
    void unknownPaymentIsNeverRefundedWithoutProof() {
        User sara = newCustomer("1000.00");
        Payment payment = payAndLoseAnswer(sara, Mode.LOST);
        MOCKS.setMode("ELECTROCO", Mode.OK, 0);

        for (int minutes : new int[] {1, 5, 15}) {
            clock.advance(Duration.ofMinutes(minutes).plusSeconds(1));
            recoveryJob.run();
        }

        Payment afterRetries = reload(payment);
        assertEquals(PaymentStatus.UNKNOWN, afterRetries.getStatus());
        assertEquals(3, afterRetries.getQueryCount());
        assertNull(afterRetries.getNextQueryAt()); // now it waits for reconciliation
        assertEquals(money("352.50"), balance(sara).held());
    }

    @Test
    void missingCallbackMakesPaymentUnknownAndRequeryCompletesIt() {
        MOCKS.setMode("TOPUPNET", Mode.NO_CALLBACK, 0);
        User sara = newCustomer("1000.00");
        Payment payment = pay(sara, "MOBILE", "100.00", "k1");
        assertEquals(PaymentStatus.SENT_TO_BILLER, payment.getStatus());

        clock.advance(Duration.ofMinutes(11));
        recoveryJob.run();
        assertEquals(PaymentStatus.UNKNOWN, reload(payment).getStatus());

        clock.advance(Duration.ofMinutes(2));
        recoveryJob.run();
        assertEquals(PaymentStatus.COMPLETED, reload(payment).getStatus());
    }

    @Test
    void heldPaymentIsSentAfterACrash() {
        User sara = newCustomer("1000.00");
        // Only the first step runs, as if PayLink had stopped right after holding the money.
        Payment payment = lifecycle.initiate(command(sara, null, "ELECTRICITY", "350.00", "k1"));
        assertEquals(PaymentStatus.FUNDS_HELD, payment.getStatus());

        clock.advance(Duration.ofMinutes(2));
        recoveryJob.run();

        assertEquals(PaymentStatus.COMPLETED, reload(payment).getStatus());
        assertEquals(1, MOCKS.requestsFor(payment.getReference()));
    }

    @Test
    void lateContradictingAnswerChangesNothingButIsAudited() {
        MOCKS.setMode("ELECTROCO", Mode.REFUSE, 0);
        User sara = newCustomer("1000.00");
        Payment payment = pay(sara, "ELECTRICITY", "350.00", "k1");

        boolean changed = lifecycle.applyResult(payment.getPaymentId(),
                BillerOperationResult.confirmed("R-9"), AttemptSource.CALLBACK);

        assertFalse(changed);
        assertEquals(PaymentStatus.REFUNDED, reload(payment).getStatus());
        assertEquals(money("1000.00"), balance(sara).available());
        assertEquals(1, jdbc.queryForObject("select count(*) from audit_log where action = 'CONTRADICTING_ANSWER'",
                Integer.class));
    }

    @Test
    void outageOfOneBillerDoesNotAffectTheOthers() {
        MOCKS.setMode("ELECTROCO", Mode.DOWN, 0);
        User sara = newCustomer("1000.00");

        assertEquals(PaymentStatus.UNKNOWN, pay(sara, "ELECTRICITY", "350.00", "k1").getStatus());
        assertEquals(PaymentStatus.COMPLETED, pay(sara, "WATER", "180.00", "k2").getStatus());
    }

    // ---------- Limits and fraud rules ----------

    @Test
    void rejectsAmountsOutsideTheLimits() {
        User sara = newCustomer("20000.00");

        assertRejected(pay(sara, "ELECTRICITY", "4.99", "k1"), "minimum payment is 5.00");
        assertRejected(pay(sara, "ELECTRICITY", "10000.01", "k2"), "maximum single payment is 10000.00");
        assertRejected(pay(sara, "MOBILE", "1000.01", "k3"), "accepts amounts from 5.00 to 1000.00");
        assertEquals(money("20000.00"), balance(sara).available());
    }

    @Test
    void basicAccountMayPayExactly5000PerDay() {
        setSetting("fraud.velocity.max-payments", "100");
        MOCKS.setMode("TOPUPNET", Mode.NO_CALLBACK, 0);
        User sara = newCustomer("20000.00");
        for (int i = 0; i < 5; i++) {
            assertEquals(PaymentStatus.SENT_TO_BILLER, pay(sara, "MOBILE", "1000.00", "k" + i).getStatus());
        }

        assertRejected(pay(sara, "ELECTRICITY", "5.00", "k6"), "Daily limit of 5000.00");

        userService.verifyCustomer(sara.getUserId(), "admin");
        assertEquals(PaymentStatus.COMPLETED, pay(sara, "ELECTRICITY", "5.00", "k7").getStatus());
    }

    @Test
    void sixthPaymentInAMinuteBlocksTheAccountForTenMinutes() {
        User sara = newCustomer("1000.00");
        for (int i = 1; i <= 5; i++) {
            assertEquals(PaymentStatus.COMPLETED, pay(sara, "ELECTRICITY", "10.00", "k" + i).getStatus());
        }

        assertRejected(pay(sara, "ELECTRICITY", "10.00", "k6"), "blocked for 10 minutes");
        clock.advance(Duration.ofMinutes(9));
        assertRejected(pay(sara, "ELECTRICITY", "10.00", "k7"), "Your account is blocked");
        clock.advance(Duration.ofMinutes(2));
        assertEquals(PaymentStatus.COMPLETED, pay(sara, "ELECTRICITY", "10.00", "k8").getStatus());
    }

    @Test
    void supportCanBlockAndUnblock() {
        User sara = newCustomer("1000.00");
        blockService.blockUser(sara.getUserId(), null, "Stolen phone", "support");

        assertRejected(pay(sara, "ELECTRICITY", "10.00", "k1"), "Stolen phone");
        blockService.unblockUser(sara.getUserId(), "support");
        assertEquals(PaymentStatus.COMPLETED, pay(sara, "ELECTRICITY", "10.00", "k2").getStatus());
    }

    @Test
    void sameKeyWithDifferentAmountIsAConflict() {
        User sara = newCustomer("1000.00");
        pay(sara, "ELECTRICITY", "100.00", "k1");

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> pay(sara, "ELECTRICITY", "200.00", "k1"));
        assertEquals(409, error.getStatusCode().value());
    }

    // ---------- Refund of a completed payment ----------

    @Test
    void approvedRefundReturnsTheMoneyOnce() {
        User sara = newCustomer("1000.00");
        Payment payment = pay(sara, "ELECTRICITY", "350.00", "k1");
        RefundRequest request = refundService.request(sara.getUserId(), payment.getPaymentId(), "Paid the wrong meter");
        assertThrows(ResponseStatusException.class,
                () -> refundService.request(sara.getUserId(), payment.getPaymentId(), "again"));

        refundService.approve(request.getRefundRequestId(), "support");
        assertThrows(ResponseStatusException.class, () -> refundService.approve(request.getRefundRequestId(), "support"));

        assertEquals(money("1000.00"), balance(sara).available());
        assertEquals(PaymentStatus.COMPLETED, reload(payment).getStatus()); // COMPLETED is final
        assertBooksAreBalanced();
    }

    // ---------- Helpers ----------

    private Payment payAndLoseAnswer(User user, Mode mode) {
        setSetting("biller.timeout-ms", "300");
        MOCKS.setMode("ELECTROCO", mode, 400);
        Payment payment = pay(user, "ELECTRICITY", "350.00", "k1");
        assertEquals(PaymentStatus.UNKNOWN, payment.getStatus());
        setSetting("biller.timeout-ms", "10000");
        return payment;
    }

    private static void assertRejected(Payment payment, String reason) {
        assertEquals(PaymentStatus.REJECTED, payment.getStatus());
        assertTrue(payment.getFailureReason().contains(reason), payment.getFailureReason());
    }

    private Payment reload(Payment payment) {
        return paymentService.getById(payment.getPaymentId());
    }

    private BigDecimal systemBalance(String code) {
        return jdbc.queryForObject("select sum(available_delta) from ledger_entries join wallets using (wallet_id) "
                + "where system_code = ?", BigDecimal.class, code);
    }

    /** No money appears or disappears, and every movement has an audit record. */
    private void assertBooksAreBalanced() {
        assertEquals(0, jdbc.queryForObject("select sum(available_delta + held_delta) from ledger_entries",
                BigDecimal.class).signum());
        assertEquals(0, jdbc.queryForObject("select count(*) from ledger_entries l where not exists "
                + "(select 1 from audit_log a where a.ledger_entry_id = l.entry_id)", Integer.class));
    }
}
