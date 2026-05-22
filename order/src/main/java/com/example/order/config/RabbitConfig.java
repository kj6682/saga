package com.example.order.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String EXCHANGE_NAME = "saga.exchange";
    public static final String RESPONSE_QUEUE = "order-response-queue";
    public static final String RESPONSE_ROUTING_KEY = "cake-store.item.reserved";

    @Bean
    public TopicExchange sagaExchange() {
        return new TopicExchange(EXCHANGE_NAME);
    }

    @Bean
    public Queue orderResponseQueue() {
        return new Queue(RESPONSE_QUEUE, true);
    }

    @Bean
    public Binding bindingResponse(Queue orderResponseQueue, TopicExchange sagaExchange) {
        return BindingBuilder.bind(orderResponseQueue).to(sagaExchange).with(RESPONSE_ROUTING_KEY);
    }

    @Bean
    public Jackson2JsonMessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
