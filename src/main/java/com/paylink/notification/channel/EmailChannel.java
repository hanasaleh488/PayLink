package com.paylink.notification.channel;

import org.springframework.stereotype.Component;

import com.paylink.accounts.User;

/** Email to the login address. */
@Component
public class EmailChannel implements NotificationChannel {

    private final MessageGateway gateway;

    public EmailChannel(MessageGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public String name() {
        return "EMAIL";
    }

    @Override
    public String addressOf(User user) {
        return user.getEmail();
    }

    @Override
    public void send(String address, String message) {
        gateway.send("/email", address, message);
    }
}
