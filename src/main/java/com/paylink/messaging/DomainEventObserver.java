package com.paylink.messaging;

/**
 * Observer pattern: a module that wants to react to events implements this interface.
 * The same event can arrive twice, so observers must be idempotent.
 */
public interface DomainEventObserver {

    boolean isInterestedIn(String eventType);

    void onEvent(DomainEvent event);
}
