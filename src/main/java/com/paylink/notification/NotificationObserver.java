package com.paylink.notification;

import org.springframework.stereotype.Component;

import com.paylink.messaging.DomainEvent;
import com.paylink.messaging.DomainEventObserver;

/** Reacts to payment events. Payment Processing does not know that notifications exist. */
@Component
public class NotificationObserver implements DomainEventObserver {

    private final NotificationService notificationService;

    public NotificationObserver(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Override
    public boolean isInterestedIn(String eventType) {
        return eventType.startsWith("payment.");
    }

    @Override
    public void onEvent(DomainEvent event) {
        notificationService.createFor(event);
    }
}
