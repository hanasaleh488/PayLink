package com.paylink.notification;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.paylink.messaging.DomainEvent;
import com.paylink.messaging.RabbitConfig;

/** Runs in the notification-worker container and hands each message to the observer. */
@Component
@Profile("rabbit")
@ConditionalOnProperty(name = "paylink.workers.notifications", havingValue = "true", matchIfMissing = true)
public class NotificationRabbitListener {

    private final NotificationObserver observer;

    public NotificationRabbitListener(NotificationObserver observer) {
        this.observer = observer;
    }

    @RabbitListener(queues = RabbitConfig.NOTIFICATIONS_QUEUE)
    public void receive(String message) {
        observer.onEvent(DomainEvent.fromJson(message));
    }
}
