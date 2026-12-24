package com.paylink.accounts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.web.server.ResponseStatusException;

import com.paylink.support.IntegrationTest;

class WalletTest extends IntegrationTest {

    @Test
    void repeatedTopUpCountsOnce() {
        User sara = newCustomer(null);

        walletService.topUpByCard(sara.getUserId(), money("100.00"), "tok_x", "t1");
        walletService.topUpByCard(sara.getUserId(), money("100.00"), "tok_x", "t1");

        assertEquals(money("100.00"), balance(sara).available());
        assertThrows(ResponseStatusException.class,
                () -> walletService.topUpByCard(sara.getUserId(), money("999.00"), "tok_x", "t1"));
    }

    @Test
    void declinedCardAddsNothing() {
        User sara = newCustomer(null);

        assertThrows(ResponseStatusException.class, () -> walletService.topUpByCard(
                sara.getUserId(), money("100.00"), WalletService.DECLINED_CARD, "t1"));
        assertEquals(money("0.00"), balance(sara).available());
    }

    @Test
    void agentCashTopUpMovesMoneyFromAgentToCustomer() {
        User agent = newAgent("300.00");
        User sara = newCustomer(null);

        walletService.topUpByAgent(agent.getUserId(), sara.getUserId(), money("200.00"), "t1");

        assertEquals(money("100.00"), balance(agent).available());
        assertEquals(money("200.00"), balance(sara).available());
        assertThrows(ResponseStatusException.class,
                () -> walletService.topUpByAgent(agent.getUserId(), sara.getUserId(), money("200.00"), "t2"));
    }

    @Test
    void ledgerAndAuditLogCannotBeChanged() {
        newCustomer("100.00");

        assertThrows(DataAccessException.class, () -> jdbc.update("update ledger_entries set available_delta = 1000000"));
        assertThrows(DataAccessException.class, () -> jdbc.update("delete from audit_log"));
    }
}
