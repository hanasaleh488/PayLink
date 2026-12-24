package com.paylink.messaging;

/** Delivers events to the observers: inside this process, or through RabbitMQ. */
public interface EventBus {

    void publish(DomainEvent event);
}
