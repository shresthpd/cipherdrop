package com.cipherdrop.shredder.config;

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
 * Shredder topology, now with a dead-letter queue. When a message exhausts its
 * retries it is rejected (not requeued) and routed to the DLX, landing in
 * {@code cipherdrop.shredder.dlq} for inspection instead of being lost silently.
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
    public Queue shredderQueue() {
        return QueueBuilder.durable(EventNames.SHREDDER_QUEUE)
                .deadLetterExchange(EventNames.DLX)
                .deadLetterRoutingKey(EventNames.SHREDDER_DLQ)
                .build();
    }

    @Bean
    public Queue shredderDlq() {
        return QueueBuilder.durable(EventNames.SHREDDER_DLQ).build();
    }

    @Bean
    public Binding shredderDlqBinding(Queue shredderDlq, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(shredderDlq).to(deadLetterExchange).with(EventNames.SHREDDER_DLQ);
    }

    @Bean
    public Binding expireBinding(Queue shredderQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(shredderQueue).to(eventsExchange).with(EventNames.FILE_EXPIRE);
    }

    @Bean
    public Binding blobDeleteBinding(Queue shredderQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(shredderQueue).to(eventsExchange).with(EventNames.BLOB_DELETE);
    }

    @Bean
    public Jackson2JsonMessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
