package com.cipherdrop.metadata.config;

import com.cipherdrop.shared.event.EventNames;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Declares the delayed-expiry topology.
 *
 * <p>An expiry request is published to {@code delayExchange}, lands in
 * {@code ttlWaitQueue} (which has no consumer), waits out its per-message TTL,
 * then dead-letters to {@code eventsExchange} with routing key
 * {@link EventNames#FILE_EXPIRE} &mdash; where the Shredder picks it up. This is
 * the native RabbitMQ delayed-message pattern; no plugin required.
 */
@Configuration
public class RabbitConfig {

    @Bean
    public TopicExchange eventsExchange() {
        return ExchangeBuilder.topicExchange(EventNames.EXCHANGE).durable(true).build();
    }

    @Bean
    public TopicExchange delayExchange() {
        return ExchangeBuilder.topicExchange(EventNames.DELAY_EXCHANGE).durable(true).build();
    }

    @Bean
    public Queue ttlWaitQueue() {
        return QueueBuilder.durable(EventNames.TTL_WAIT_QUEUE)
                .deadLetterExchange(EventNames.EXCHANGE)
                .deadLetterRoutingKey(EventNames.FILE_EXPIRE)
                .build();
    }

    @Bean
    public Binding delayBinding(Queue ttlWaitQueue, TopicExchange delayExchange) {
        return BindingBuilder.bind(ttlWaitQueue).to(delayExchange).with(EventNames.FILE_EXPIRE);
    }

    @Bean
    public Jackson2JsonMessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory,
                                         Jackson2JsonMessageConverter converter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(converter);
        return template;
    }
}
