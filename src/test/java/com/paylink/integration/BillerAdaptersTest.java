package com.paylink.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.paylink.integration.aquaco.AquaCoAdapter;
import com.paylink.integration.electroco.ElectroCoV1Adapter;
import com.paylink.integration.electroco.ElectroCoV2Adapter;
import com.paylink.integration.topupnet.TopUpNetAdapter;
import com.paylink.mockbillers.MockBillerServer.Mode;
import com.paylink.support.IntegrationTest;

/** Every adapter talks to the mock billers over real HTTP. */
class BillerAdaptersTest extends IntegrationTest {

    private static final BillerPaymentRequest PAY_350 =
            new BillerPaymentRequest("PL-TEST", METER, new BigDecimal("350.00"));

    @Autowired
    private BillerHttpClient http;
    @Autowired
    private ElectroCoV2Adapter electroCoV2;
    @Autowired
    private AquaCoAdapter aquaCo;
    @Autowired
    private TopUpNetAdapter topUpNet;
    @Autowired
    private BillerIntegrationService integration;

    /** The change request: both versions behave the same for the rest of PayLink. */
    @Test
    void electroCoV1AndV2GiveTheSameResults() {
        String url = "http://localhost:" + MOCKS.port() + "/electroco";
        for (BillerAdapter adapter : List.of(new ElectroCoV1Adapter(http, url), electroCoV2)) {
            MOCKS.reset();
            assertEquals("ELECTROCO", adapter.billerCode());
            assertEquals(money("350.00"), adapter.inquireBill(METER).amountDue());
            assertFalse(adapter.inquireBill("00000099").found());

            assertEquals(BillerOutcome.NOT_FOUND, adapter.queryPayment("PL-TEST").outcome());
            assertEquals(BillerOutcome.CONFIRMED, adapter.payBill(PAY_350).outcome());
            assertEquals(BillerOutcome.CONFIRMED, adapter.queryPayment("PL-TEST").outcome());
            assertEquals(BillerOutcome.REFUSED, adapter.payBill(
                    new BillerPaymentRequest("PL-HIGH", METER, money("350.01"))).outcome());

            List<SettlementLine> lines = adapter.parseSettlementFile(
                    adapter.downloadSettlementFile(LocalDate.now(clock)));
            assertEquals(1, lines.size());
            assertEquals(money("350.00"), lines.get(0).amount());
        }
    }

    @Test
    void electroCoV2RefusesAWrongSignature() {
        ElectroCoV2Adapter wrongSecret = new ElectroCoV2Adapter(
                http, "http://localhost:" + MOCKS.port() + "/electroco", "wrong", clock);

        // Not a clear refusal of the payment, so it must not be treated as one.
        assertEquals(BillerOutcome.UNKNOWN, wrongSecret.payBill(PAY_350).outcome());
        assertFalse(MOCKS.hasPaid("PL-TEST"));
    }

    @Test
    void aquaCoSpeaksXmlWithItsOwnCodes() {
        assertEquals(money("180.00"), aquaCo.inquireBill(METER).amountDue());
        assertFalse(aquaCo.inquireBill("00000099").found());
        assertEquals(BillerOutcome.NOT_FOUND, aquaCo.queryPayment("PL-W").outcome());
        assertEquals(BillerOutcome.CONFIRMED,
                aquaCo.payBill(new BillerPaymentRequest("PL-W", METER, money("180.00"))).outcome());

        BillerOperationResult refused = aquaCo.payBill(new BillerPaymentRequest("PL-X", METER, money("181.00")));
        assertEquals(BillerOutcome.REFUSED, refused.outcome());
        assertEquals("17", refused.code());
    }

    @Test
    void topUpNetAcceptsFirst() {
        MOCKS.setMode("TOPUPNET", Mode.NO_CALLBACK, 0);

        assertNull(topUpNet.inquireBill(PHONE).amountDue());
        assertEquals(BillerOutcome.ACCEPTED,
                topUpNet.payBill(new BillerPaymentRequest("PL-T", PHONE, money("50.00"))).outcome());
        assertEquals(BillerOutcome.CONFIRMED, topUpNet.queryPayment("PL-T").outcome());
    }

    @Test
    void connectionThatWasNeverOpenedIsASafeRefusal() {
        BillerAdapter offline = new ElectroCoV1Adapter(http, "http://localhost:1");
        BillerIntegrationService service = new BillerIntegrationService(new BillerAdapterFactory(List.of(offline)), 5);

        assertEquals(BillerOutcome.REFUSED, service.payBill("ELECTROCO", PAY_350).outcome());
        assertEquals(BillerOutcome.UNKNOWN, service.queryPayment("ELECTROCO", "PL-TEST").outcome());
    }

    @Test
    void serverErrorIsNotProofOfARefusal() {
        MOCKS.setMode("AQUACO", Mode.DOWN, 0);

        assertEquals(BillerOutcome.UNKNOWN,
                integration.payBill("AQUACO", new BillerPaymentRequest("PL-W", METER, money("10.00"))).outcome());
    }

    /** Bulkhead: a hanging biller may only keep a limited number of threads waiting. */
    @Test
    void tooManyWaitingCallsAreRefusedWithoutSending() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        BillerAdapter hanging = new ElectroCoV1Adapter(http, "http://unused") {
            @Override
            public BillerOperationResult payBill(BillerPaymentRequest request) {
                started.countDown();
                try {
                    release.await(10, TimeUnit.SECONDS);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
                return BillerOperationResult.confirmed("R");
            }
        };
        BillerIntegrationService service = new BillerIntegrationService(new BillerAdapterFactory(List.of(hanging)), 1);

        Thread first = new Thread(() -> service.payBill("ELECTROCO", PAY_350));
        first.start();
        assertTrue(started.await(5, TimeUnit.SECONDS));

        BillerOperationResult second = service.payBill("ELECTROCO", PAY_350);
        release.countDown();
        first.join();

        assertEquals(BillerOutcome.REFUSED, second.outcome());
        assertEquals("BILLER_BUSY", second.code());
        assertEquals(BillerOutcome.CONFIRMED, service.payBill("ELECTROCO", PAY_350).outcome()); // the slot is free again
    }

    @Test
    void factoryKnowsOnlyRegisteredBillers() {
        BillerAdapterFactory factory = new BillerAdapterFactory(List.of(aquaCo));

        assertEquals(aquaCo, factory.getAdapter("AQUACO"));
        assertThrows(IllegalArgumentException.class, () -> factory.getAdapter("NOBODY"));
        assertThrows(IllegalStateException.class, () -> new BillerAdapterFactory(List.of(aquaCo, aquaCo)));
    }

    @Test
    void settlementFileMustBeWellFormed() {
        assertThrows(IllegalArgumentException.class, () -> SettlementCsv.parse(""));
        assertThrows(IllegalArgumentException.class,
                () -> SettlementCsv.parse("reference,biller_reference,amount\nPL-1,R-1"));
        assertThrows(IllegalArgumentException.class,
                () -> SettlementCsv.parse("reference,biller_reference,amount\nPL-1,R-1,ten"));
    }
}
