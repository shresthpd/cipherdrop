package com.cipherdrop.notification.config;

import com.cipherdrop.shared.event.EventNames;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Notification topology with a dead-letter queue. A notification that can't be
 * delivered after retries is dead-lettered to {@code cipherdrop.notification.dlq}
 * rather than lost.
 */
@Configuration
public class RabbitTopology {

    @Bean
    public TopicExchange eventsExchange() {
        return ExchangeBuilder.topicExchange(EventNames.EXCHANGE).durable(true).build();
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return ExchangeBuilder.directExchange(EventNames.DLX).durable(true).build();
    }

    @Bean
    public Queue notificationQueue() {
        return QueueBuilder.durable(EventNames.NOTIFICATION_QUEUE)
                .deadLetterExchange(EventNames.DLX)
                .deadLetterRoutingKey(EventNames.NOTIFICATION_DLQ)
                .build();
    }

    @Bean
    public Queue notificationDlq() {
        return QueueBuilder.durable(EventNames.NOTIFICATION_DLQ).build();
    }

    @Bean
    public Binding notificationDlqBinding(Queue notificationDlq, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(notificationDlq).to(deadLetterExchange).with(EventNames.NOTIFICATION_DLQ);
    }

    @Bean
    public Binding downloadedBinding(Queue notificationQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(notificationQueue).to(eventsExchange).with(EventNames.FILE_DOWNLOADED);
    }

    @Bean
    public Jackson2JsonMessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
