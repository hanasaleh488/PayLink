package com.paylink.messaging;

import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Default when you start PayLink from Eclipse: no message broker is needed. */
@Component
@Profile("!rabbit")
public class InProcessEventBus implements EventBus {

    private final List<DomainEventObserver> observers;

    public InProcessEventBus(List<DomainEventObserver> observers) {
        this.observers = observers;
    }

    @Override
    public void publish(DomainEvent event) {
        observers.stream()
                .filter(observer -> observer.isInterestedIn(event.type()))
                .forEach(observer -> observer.onEvent(event));
    }
}
