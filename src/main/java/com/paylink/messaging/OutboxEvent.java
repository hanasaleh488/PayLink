package com.paylink.messaging;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "outbox_events")
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long outboxId;

    @Column(nullable = false, unique = true, length = 40)
    private String eventId;

    @Column(nullable = false, length = 50)
    private String eventType;

    @Column(nullable = false, columnDefinition = "text")
    private String payload;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant nextAttemptAt;

    private Instant publishedAt;

    protected OutboxEvent() {
    }

    OutboxEvent(DomainEvent event, Instant now) {
        this.eventId = event.eventId();
        this.eventType = event.type();
        this.payload = event.toJson();
        this.createdAt = now;
        this.nextAttemptAt = now;
    }

    void leaseUntil(Instant until) {
        this.nextAttemptAt = until;
    }

    void markPublished(Instant now) {
        this.publishedAt = now;
    }

    public Long getOutboxId() {
        return outboxId;
    }

    public String getPayload() {
        return payload;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }
}
