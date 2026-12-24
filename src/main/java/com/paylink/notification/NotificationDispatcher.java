package com.paylink.notification;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.paylink.accounts.UserService;
import com.paylink.common.RetryCommandRunner;
import com.paylink.notification.channel.NotificationChannel;

/** Sends the messages that are due. It never runs inside a payment, so a dead SMS provider cannot stop one. */
@Component
@ConditionalOnProperty(name = "paylink.workers.notifications", havingValue = "true", matchIfMissing = true)
public class NotificationDispatcher {

    private final NotificationService notificationService;
    private final UserService userService;
    private final RetryCommandRunner runner;
    private final Map<String, NotificationChannel> channels = new HashMap<>();

    public NotificationDispatcher(NotificationService notificationService, UserService userService,
                                  RetryCommandRunner runner, List<NotificationChannel> channels) {
        this.notificationService = notificationService;
        this.userService = userService;
        this.runner = runner;
        channels.forEach(channel -> this.channels.put(channel.name(), channel));
    }

    /** Repeats until nothing is due, so a busy minute does not leave a growing queue behind. */
    @Scheduled(fixedDelay = 1_000)
    public void sendDueNotifications() {
        List<Notification> due = notificationService.claimDueNotifications();
        while (!due.isEmpty()) {
            runner.runAll(due.stream().map(this::commandFor).toList());
            due = notificationService.claimDueNotifications();
        }
    }

    private SendNotificationCommand commandFor(Notification notification) {
        return new SendNotificationCommand(notification, userService.getById(notification.getUserId()),
                channels.get(notification.getChannel()), notificationService);
    }
}
