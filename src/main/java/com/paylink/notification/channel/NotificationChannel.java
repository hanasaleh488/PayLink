package com.paylink.notification.channel;

import com.paylink.accounts.User;

/**
 * One way to reach a customer. A new channel only needs a new class that implements this
 * interface and its name in paylink.notifications.channels.
 */
public interface NotificationChannel {

    String name();

    /** Where the message goes, or null when this user cannot be reached on this channel. */
    String addressOf(User user);

    /** Throws a RuntimeException when the provider did not take the message. */
    void send(String address, String message);
}
