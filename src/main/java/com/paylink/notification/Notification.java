package com.paylink.notification;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long notificationId;

    /** Together with the channel this is unique, so an event that arrives twice sends one message. */
    @Column(nullable = false, length = 40)
    private String eventId;

    @Column(nullable = false)
    private Long userId;

    @Column(length = 40)
    private String paymentReference;

    @Column(nullable = false, length = 20)
    private String channel;

    @Column(nullable = false, length = 500)
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationStatus status;

    @Column(nullable = false)
    private int attempts;

    @Column(nullable = false)
    private Instant nextAttemptAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant sentAt;

    protected Notification() {
    }

    Notification(String eventId, Long userId, String paymentReference, String channel, String message, Instant now) {
        this.eventId = eventId;
        this.userId = userId;
        this.paymentReference = paymentReference;
        this.channel = channel;
        this.message = message.length() > 500 ? message.substring(0, 500) : message;
        this.status = NotificationStatus.PENDING;
        this.nextAttemptAt = now;
        this.createdAt = now;
    }

    void leaseUntil(Instant until) {
        this.nextAttemptAt = until;
    }

    void markSent(Instant now) {
        this.attempts++;
        this.status = NotificationStatus.SENT;
        this.sentAt = now;
    }

    /** The first attempt plus maxRetries retries, then the message is given up. */
    void markFailed(int maxRetries, Instant nextTry) {
        this.attempts++;
        if (attempts > maxRetries) {
            this.status = NotificationStatus.UNDELIVERED;
        } else {
            this.nextAttemptAt = nextTry;
        }
    }

    public Long getNotificationId() {
        return notificationId;
    }

    public Long getUserId() {
        return userId;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public String getChannel() {
        return channel;
    }

    public String getMessage() {
        return message;
    }

    public NotificationStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getSentAt() {
        return sentAt;
    }
}
