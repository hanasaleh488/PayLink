package com.paylink;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import com.paylink.accounts.User;
import com.paylink.integration.BillInquiryResult;
import com.paylink.integration.BillerAdapter;
import com.paylink.integration.BillerOperationResult;
import com.paylink.integration.BillerPaymentRequest;
import com.paylink.payment.Payment;
import com.paylink.payment.PaymentCommand;
import com.paylink.payment.PaymentStatus;
import com.paylink.support.IntegrationTest;

/**
 * Hard case 8: a new biller needs one adapter class and configuration (catalog rows), nothing else.
 * This test adds NetCo from the outside, without touching any existing class.
 */
@Import(NewBillerTest.NetCoConfiguration.class)
class NewBillerTest extends IntegrationTest {

    static class NetCoAdapter implements BillerAdapter {

        private final Map<String, String> receipts = new ConcurrentHashMap<>();

        @Override
        public String billerCode() {
            return "NETCO";
        }

        @Override
        public BillInquiryResult inquireBill(String billReference) {
            return BillInquiryResult.found("NetCo customer", null);
        }

        @Override
        public BillerOperationResult payBill(BillerPaymentRequest request) {
            receipts.put(request.paymentReference(), "N-1");
            return BillerOperationResult.confirmed("N-1");
        }

        @Override
        public BillerOperationResult queryPayment(String paymentReference) {
            return receipts.containsKey(paymentReference)
                    ? BillerOperationResult.confirmed(receipts.get(paymentReference))
                    : BillerOperationResult.notFound();
        }

        @Override
        public String downloadSettlementFile(LocalDate businessDate) {
            return "reference,biller_reference,amount\n";
        }
    }

    @TestConfiguration
    static class NetCoConfiguration {
        @Bean
        BillerAdapter netCoAdapter() {
            return new NetCoAdapter();
        }
    }

    @AfterEach
    void disableAgain() {
        jdbc.update("update billers set status = 'DISABLED' where code = 'NETCO'");
    }

    @Test
    @DisplayName("Case 8: a new biller works with an adapter and catalog configuration only")
    void newBillerNeedsOnlyAnAdapter() {
        jdbc.update("update billers set status = 'ACTIVE' where code = 'NETCO'");
        User sara = newCustomer("1000.00");

        Payment payment = paymentService.pay(new PaymentCommand(sara.getUserId(), null, serviceId("INTERNET"),
                "0223456789", money("250.00"), "k1"));

        assertEquals(PaymentStatus.COMPLETED, payment.getStatus());
        assertEquals(money("4.00"), payment.getFee()); // tiered fee: above 200 EGP
        assertEquals(money("746.00"), balance(sara).available());
    }
}
