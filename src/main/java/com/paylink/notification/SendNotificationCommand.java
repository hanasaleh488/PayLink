package com.paylink.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.paylink.accounts.User;
import com.paylink.common.RetryCommand;
import com.paylink.notification.channel.NotificationChannel;

/** One delivery attempt. A failure is recorded, and the dispatcher creates a new command later. */
record SendNotificationCommand(Notification notification, User user, NotificationChannel channel,
                               NotificationService service) implements RetryCommand {

    private static final Logger log = LoggerFactory.getLogger(SendNotificationCommand.class);

    @Override
    public void execute() {
        try {
            String address = channel.addressOf(user);
            if (address == null) {
                throw new IllegalStateException("The user has no address for this channel");
            }
            channel.send(address, notification.getMessage());
        } catch (RuntimeException ex) {
            log.warn("{} failed: {}", describe(), ex.getMessage());
            service.markFailed(notification.getNotificationId());
            return;
        }
        service.markSent(notification.getNotificationId());
    }

    @Override
    public String describe() {
        return channel.name() + " notification " + notification.getNotificationId();
    }
}
