package com.paylink.reconciliation;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.paylink.messaging.DomainEvent;
import com.paylink.messaging.RabbitConfig;

/** Runs in the reconciliation-worker container. */
@Component
@Profile("rabbit")
@ConditionalOnProperty(name = "paylink.workers.reconciliation", havingValue = "true", matchIfMissing = true)
public class ReconciliationRabbitListener {

    private final ReconciliationObserver observer;

    public ReconciliationRabbitListener(ReconciliationObserver observer) {
        this.observer = observer;
    }

    @RabbitListener(queues = RabbitConfig.RECONCILIATION_QUEUE)
    public void receive(String message) {
        observer.onEvent(DomainEvent.fromJson(message));
    }
}
