package com.paylink.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.paylink.accounts.User;
import com.paylink.notification.NotificationObserver;
import com.paylink.payment.Payment;
import com.paylink.support.IntegrationTest;

class OutboxTest extends IntegrationTest {

    @Autowired
    private OutboxService outboxService;
    @Autowired
    private NotificationObserver notificationObserver;

    @Test
    void eventSurvivesABrokerFailure() {
        User sara = newCustomer("1000.00");
        pay(sara, "ELECTRICITY", "100.00", "k1");
        OutboxRelay brokenRelay = new OutboxRelay(outboxService, event -> {
            throw new IllegalStateException("broker is down");
        });

        brokenRelay.publishDueEvents();
        assertEquals(1, openEvents());

        clock.advance(Duration.ofSeconds(61));
        outboxRelay.publishDueEvents();
        assertEquals(0, openEvents());
        assertEquals(2, countNotifications()); // SMS and push
    }

    @Test
    void sameEventTwiceSendsOneMessagePerChannel() {
        User sara = newCustomer("1000.00");
        Payment payment = pay(sara, "ELECTRICITY", "100.00", "k1");
        DomainEvent event = new DomainEvent("event-1", EventType.PAYMENT_COMPLETED, Map.of(
                "userId", String.valueOf(sara.getUserId()), "reference", payment.getReference(),
                "amount", "100.00", "total", "102.50"));

        notificationObserver.onEvent(event);
        notificationObserver.onEvent(DomainEvent.fromJson(event.toJson()));

        assertEquals(2, countNotifications());
    }

    private int openEvents() {
        return jdbc.queryForObject("select count(*) from outbox_events where published_at is null", Integer.class);
    }

    private int countNotifications() {
        return jdbc.queryForObject("select count(*) from notifications", Integer.class);
    }
}
