package com.paylink.messaging;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Moves events from the outbox table to the event bus. Every event is delivered at least once. */
@Component
@ConditionalOnProperty(name = "paylink.workers.payments", havingValue = "true", matchIfMissing = true)
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxService outboxService;
    private final EventBus eventBus;

    public OutboxRelay(OutboxService outboxService, EventBus eventBus) {
        this.outboxService = outboxService;
        this.eventBus = eventBus;
    }

    /** Repeats until nothing is due. A failed event is leased for a minute, so it cannot cause an endless loop. */
    @Scheduled(fixedDelay = 500)
    public void publishDueEvents() {
        List<OutboxEvent> due = outboxService.claimDueEvents();
        while (!due.isEmpty()) {
            due.forEach(this::publish);
            due = outboxService.claimDueEvents();
        }
    }

    private void publish(OutboxEvent event) {
        try {
            eventBus.publish(DomainEvent.fromJson(event.getPayload()));
            outboxService.markPublished(event.getOutboxId());
        } catch (RuntimeException ex) {
            log.warn("Event {} could not be delivered and will be sent again in one minute", event.getOutboxId(), ex);
        }
    }
}
