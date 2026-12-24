package com.paylink.notification.channel;

import org.springframework.stereotype.Component;

import com.paylink.accounts.User;

/** Text message to the phone number. */
@Component
public class SmsChannel implements NotificationChannel {

    private final MessageGateway gateway;

    public SmsChannel(MessageGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public String name() {
        return "SMS";
    }

    @Override
    public String addressOf(User user) {
        return user.getPhone();
    }

    @Override
    public void send(String address, String message) {
        gateway.send("/sms", address, message);
    }
}
