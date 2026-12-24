package com.paylink.messaging;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transactional outbox: the event is saved in the same transaction as the business change.
 * Either both are stored or neither is, even when the broker is down at that moment.
 */
@Service
public class OutboxService {

    private static final Duration LEASE = Duration.ofSeconds(60);

    private final OutboxEventRepository repository;
    private final Clock clock;

    public OutboxService(OutboxEventRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void add(String type, Map<String, String> data) {
        repository.save(new OutboxEvent(new DomainEvent(UUID.randomUUID().toString(), type, data), clock.instant()));
    }

    /** Reserves due events for one minute. If this process dies, they become due again afterwards. */
    @Transactional
    public List<OutboxEvent> claimDueEvents() {
        List<OutboxEvent> events = repository.findDueForUpdate(clock.instant());
        events.forEach(event -> event.leaseUntil(clock.instant().plus(LEASE)));
        return repository.saveAll(events);
    }

    @Transactional
    public void markPublished(Long outboxId) {
        OutboxEvent event = repository.findById(outboxId).orElseThrow();
        event.markPublished(clock.instant());
        repository.save(event);
    }
}
