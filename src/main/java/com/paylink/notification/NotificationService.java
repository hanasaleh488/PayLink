package com.paylink.notification;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.paylink.messaging.DomainEvent;
import com.paylink.settings.SettingKey;
import com.paylink.settings.SettingsService;

/** Stores messages and their delivery state. NotificationDispatcher does the sending. */
@Service
public class NotificationService {

    private static final Duration LEASE = Duration.ofSeconds(60);

    private final NotificationRepository repository;
    private final SettingsService settings;
    private final Clock clock;
    private final List<String> channels;

    public NotificationService(NotificationRepository repository, SettingsService settings, Clock clock,
                               @Value("${paylink.notifications.channels:SMS,PUSH}") String channels) {
        this.repository = repository;
        this.settings = settings;
        this.clock = clock;
        this.channels = List.of(channels.split("\\s*,\\s*"));
    }

    /** Safe to call twice with the same event. */
    @Transactional
    public void createFor(DomainEvent event) {
        String message = MessageTemplates.textFor(event);
        for (String channel : channels) {
            if (!repository.existsByEventIdAndChannel(event.eventId(), channel)) {
                repository.save(new Notification(event.eventId(), event.getLong("userId"),
                        event.get("reference"), channel, message, clock.instant()));
            }
        }
    }

    @Transactional
    public List<Notification> claimDueNotifications() {
        Instant now = clock.instant();
        List<Notification> due = repository.findDueForUpdate(now);
        due.forEach(notification -> notification.leaseUntil(now.plus(LEASE)));
        return repository.saveAll(due);
    }

    @Transactional
    public void markSent(Long notificationId) {
        Notification notification = repository.findById(notificationId).orElseThrow();
        notification.markSent(clock.instant());
        repository.save(notification);
    }

    @Transactional
    public void markFailed(Long notificationId) {
        Notification notification = repository.findById(notificationId).orElseThrow();
        notification.markFailed(settings.getInt(SettingKey.NOTIFICATION_MAX_RETRIES),
                clock.instant().plusSeconds(settings.getInt(SettingKey.NOTIFICATION_RETRY_DELAY_SECONDS)));
        repository.save(notification);
    }

    public List<Notification> getForUser(Long userId) {
        return repository.findTop100ByUserIdOrderByNotificationIdDesc(userId);
    }

    public List<Notification> getForPayment(String paymentReference) {
        return repository.findByPaymentReferenceOrderByNotificationIdAsc(paymentReference);
    }
}
