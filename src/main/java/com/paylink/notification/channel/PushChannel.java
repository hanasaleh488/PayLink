package com.paylink.notification.channel;

import org.springframework.stereotype.Component;

import com.paylink.accounts.User;

/** Push message to the mobile app. The device address is simulated. */
@Component
public class PushChannel implements NotificationChannel {

    private final MessageGateway gateway;

    public PushChannel(MessageGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public String name() {
        return "PUSH";
    }

    @Override
    public String addressOf(User user) {
        return "device-of-user-" + user.getUserId();
    }

    @Override
    public void send(String address, String message) {
        gateway.send("/push", address, message);
    }
}
