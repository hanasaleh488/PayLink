package com.paylink.messaging;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** One exchange, one queue per consuming module, and one dead-letter queue per module. */
@Configuration
@Profile("rabbit")
public class RabbitConfig {

    public static final String EXCHANGE = "paylink.events";
    public static final String NOTIFICATIONS_QUEUE = "paylink.notifications";
    public static final String RECONCILIATION_QUEUE = "paylink.reconciliation";

    @Bean
    public Declarables paylinkTopology() {
        TopicExchange exchange = new TopicExchange(EXCHANGE);
        Queue notifications = queue(NOTIFICATIONS_QUEUE);
        Queue reconciliation = queue(RECONCILIATION_QUEUE);

        return new Declarables(
                exchange,
                notifications,
                reconciliation,
                QueueBuilder.durable(NOTIFICATIONS_QUEUE + ".dead").build(),
                QueueBuilder.durable(RECONCILIATION_QUEUE + ".dead").build(),
                BindingBuilder.bind(notifications).to(exchange).with("payment.*"),
                BindingBuilder.bind(reconciliation).to(exchange).with("settlement.*"));
    }

    private static Queue queue(String name) {
        // An empty exchange name is RabbitMQ's default exchange: it routes by queue name.
        return QueueBuilder.durable(name)
                .deadLetterExchange("")
                .deadLetterRoutingKey(name + ".dead")
                .build();
    }
}
