package com.example.cake_store.config;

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
    
    public static final String RESERVE_QUEUE = "cake-store-reserve-queue";
    public static final String RESERVE_ROUTING_KEY = "order.item.reserve";

    public static final String COMPENSATE_QUEUE = "cake-store-compensate-queue";
    public static final String COMPENSATE_ROUTING_KEY = "order.item.compensate";

    @Bean
    public TopicExchange sagaExchange() {
        return new TopicExchange(EXCHANGE_NAME);
    }

    @Bean
    public Queue reserveQueue() {
        return new Queue(RESERVE_QUEUE, true);
    }

    @Bean
    public Queue compensateQueue() {
        return new Queue(COMPENSATE_QUEUE, true);
    }

    @Bean
    public Binding bindingReserve(Queue reserveQueue, TopicExchange sagaExchange) {
        return BindingBuilder.bind(reserveQueue).to(sagaExchange).with(RESERVE_ROUTING_KEY);
    }

    @Bean
    public Binding bindingCompensate(Queue compensateQueue, TopicExchange sagaExchange) {
        return BindingBuilder.bind(compensateQueue).to(sagaExchange).with(COMPENSATE_ROUTING_KEY);
    }

    @Bean
    public Jackson2JsonMessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
