package com.paylink;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.paylink.accounts.User;
import com.paylink.accounts.WalletBalance;
import com.paylink.common.Hmac;
import com.paylink.integration.topupnet.TopUpNetCallbackController;
import com.paylink.mockbillers.MockBillerServer.Mode;
import com.paylink.notification.Notification;
import com.paylink.notification.NotificationService;
import com.paylink.notification.NotificationStatus;
import com.paylink.payment.Payment;
import com.paylink.payment.PaymentStatus;
import com.paylink.reconciliation.ReconciliationRecord;
import com.paylink.reconciliation.ReconciliationResult;
import com.paylink.reconciliation.SettlementFile;
import com.paylink.reconciliation.SettlementIntakeService;
import com.paylink.support.IntegrationTest;

/** One test for each of the hard cases 1 to 7 in section 2.7. Case 8 is in NewBillerTest. */
class HardCasesTest extends IntegrationTest {

    @Autowired
    private NotificationService notificationService;
    @Autowired
    private TopUpNetCallbackController topUpNetCallback;
    @Autowired
    private SettlementIntakeService settlementIntake;

    @Test
    @DisplayName("Case 1: the same payment sent twice is charged once")
    void samePaymentTwice() throws Exception {
        User sara = newCustomer("1000.00");

        List<Payment> results = atTheSameTime(8, i -> pay(sara, "ELECTRICITY", "350.00", "same-key"));
        Payment later = pay(sara, "ELECTRICITY", "350.00", "same-key");

        assertEquals(1, results.stream().map(Payment::getPaymentId).distinct().count());
        assertEquals(results.get(0).getPaymentId(), later.getPaymentId());
        assertEquals(PaymentStatus.COMPLETED, later.getStatus());
        assertEquals(1, MOCKS.requestsFor(later.getReference()));
        assertBalance(sara, "647.50", "0.00");
    }

    @Test
    @DisplayName("Case 2: no answer within the timeout makes the payment UNKNOWN and keeps the money held")
    void billerIsTooSlow() {
        // The real values are 10 s timeout and 12 s answer. The test uses the same ratio to stay fast.
        setSetting("biller.timeout-ms", "500");
        MOCKS.setMode("ELECTROCO", Mode.SLOW, 600);
        User sara = newCustomer("1000.00");

        Payment payment = pay(sara, "ELECTRICITY", "350.00", "k1");

        assertEquals(PaymentStatus.UNKNOWN, payment.getStatus());
        assertBalance(sara, "647.50", "352.50");
        runNotificationJobs();
        assertTrue(MOCKS.messages().stream().anyMatch(message -> message.text().contains("is being processed")));
    }

    @Test
    @DisplayName("Case 3: a refusal by AquaCo returns the money and tells the customer why")
    void aquaCoRefuses() {
        User sara = newCustomer("1000.00");

        Payment payment = pay(sara, "WATER", "200.00", "k1"); // the bill is only 180.00

        assertEquals(PaymentStatus.REFUNDED, payment.getStatus());
        assertEquals(List.of(PaymentStatus.INITIATED, PaymentStatus.FUNDS_HELD, PaymentStatus.SENT_TO_BILLER,
                PaymentStatus.FAILED, PaymentStatus.REFUNDED), statusHistory(payment));
        assertBalance(sara, "1000.00", "0.00");
        runNotificationJobs();
        assertTrue(MOCKS.messages().stream().anyMatch(message -> message.channel().equals("SMS")
                && message.text().contains("the amount is higher than the bill")));
    }

    @Test
    @DisplayName("Case 4: two payments at the same moment never make the balance negative")
    void twoPaymentsOneBalance() throws Exception {
        for (int round = 0; round < 10; round++) {
            User sara = newCustomer("400.00"); // enough for one payment of 352.50

            List<Payment> results = atTheSameTime(2, i -> pay(sara, "ELECTRICITY", "350.00", "key-" + i));

            assertEquals(1, count(results, PaymentStatus.COMPLETED));
            assertEquals(1, count(results, PaymentStatus.REJECTED));
            assertBalance(sara, "47.50", "0.00");
        }
    }

    @Test
    @DisplayName("Case 5: a dead SMS provider does not stop the payment")
    void smsProviderIsDown() {
        MOCKS.setMode("MESSAGES", Mode.DOWN, 0);
        User sara = newCustomer("1000.00");

        Payment payment = pay(sara, "ELECTRICITY", "350.00", "k1");
        assertEquals(PaymentStatus.COMPLETED, payment.getStatus());

        runNotificationJobs();
        for (int retry = 1; retry <= 3; retry++) {
            assertEquals(NotificationStatus.PENDING, sms(payment).getStatus());
            clock.advance(Duration.ofSeconds(31));
            runNotificationJobs();
        }
        assertEquals(NotificationStatus.UNDELIVERED, sms(payment).getStatus());
        assertEquals(4, sms(payment).getAttempts()); // the first attempt and 3 retries
        assertEquals(PaymentStatus.COMPLETED, paymentService.getById(payment.getPaymentId()).getStatus());
    }

    @Test
    @DisplayName("Case 6: a second callback from TopUpNet is ignored and logged")
    void callbackArrivesTwice() {
        MOCKS.setMode("TOPUPNET", Mode.NO_CALLBACK, 0); // the test sends the callbacks itself
        User sara = newCustomer("1000.00");
        Payment payment = pay(sara, "MOBILE", "100.00", "k1");
        assertEquals(PaymentStatus.SENT_TO_BILLER, payment.getStatus());

        String body = "{\"transactionId\":\"" + payment.getReference() + "\",\"ticket\":\"T-1\",\"status\":\"success\"}";
        String signature = Hmac.sign("topupnet-dev-secret", body);

        assertEquals(Map.of("result", "processed"), topUpNetCallback.receive(body, signature));
        assertEquals(Map.of("result", "ignored"), topUpNetCallback.receive(body, signature));

        assertEquals(PaymentStatus.COMPLETED, paymentService.getById(payment.getPaymentId()).getStatus());
        assertBalance(sara, "898.50", "0.00");
        assertEquals(1, jdbc.queryForObject("select count(*) from audit_log where action = 'DUPLICATE_ANSWER_IGNORED' "
                + "and entity_id = ?", Integer.class, payment.getReference()));
    }

    @Test
    @DisplayName("Case 7: a payment that failed in PayLink but was paid at the biller is flagged")
    void settlementListsFailedPayment() {
        MOCKS.setMode("ELECTROCO", Mode.REFUSE, 0);
        User sara = newCustomer("1000.00");
        Payment payment = pay(sara, "ELECTRICITY", "350.00", "k1");
        assertEquals(PaymentStatus.REFUNDED, payment.getStatus());

        LocalDate today = LocalDate.now(clock);
        clock.advance(Duration.ofDays(1));
        String csv = "reference,biller_reference,amount\n" + payment.getReference() + ",R-1,35000\n"; // piasters
        SettlementFile file = settlementIntake.receive("ELECTROCO", today, csv, "test");
        outboxRelay.publishDueEvents();

        List<ReconciliationRecord> report = settlementIntake.getRecords(file.getSettlementFileId());
        assertEquals(1, report.size());
        assertEquals(ReconciliationResult.PAID_AT_BILLER_BUT_NOT_IN_PAYLINK, report.get(0).getResult());
        assertTrue(report.get(0).isNeedsReview());
        // Only reported: reconciliation does not take the money again by itself.
        assertBalance(sara, "1000.00", "0.00");
    }

    // ---------- Helpers ----------

    private interface Action<T> {
        T run(int number) throws Exception;
    }

    private static <T> List<T> atTheSameTime(int threads, Action<T> action) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<T>> futures = pool.invokeAll(IntStream.range(0, threads)
                    .<Callable<T>>mapToObj(i -> () -> action.run(i)).toList());
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get());
            }
            return results;
        } finally {
            pool.shutdown();
        }
    }

    private static long count(List<Payment> payments, PaymentStatus status) {
        return payments.stream().filter(payment -> payment.getStatus() == status).count();
    }

    private List<PaymentStatus> statusHistory(Payment payment) {
        return paymentService.getHistory(payment.getPaymentId()).stream().map(change -> change.getToStatus()).toList();
    }

    private Notification sms(Payment payment) {
        List<Notification> sms = notificationService.getForPayment(payment.getReference()).stream()
                .filter(notification -> notification.getChannel().equals("SMS")).toList();
        assertEquals(1, sms.size());
        return sms.get(0);
    }

    private void assertBalance(User user, String available, String held) {
        WalletBalance balance = balance(user);
        assertEquals(money(available), balance.available());
        assertEquals(money(held), balance.held());
    }
}
