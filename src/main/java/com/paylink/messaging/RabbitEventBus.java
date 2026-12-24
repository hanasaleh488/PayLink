package com.paylink.messaging;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("rabbit")
public class RabbitEventBus implements EventBus {

    private final RabbitTemplate rabbitTemplate;

    public RabbitEventBus(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @Override
    public void publish(DomainEvent event) {
        // Waits for the broker's confirmation. If it does not come, the outbox sends the event again.
        rabbitTemplate.invoke(operations -> {
            operations.convertAndSend(RabbitConfig.EXCHANGE, event.type(), event.toJson());
            operations.waitForConfirmsOrDie(5_000);
            return null;
        });
    }
}
