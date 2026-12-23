package com.edgareldy.springrabbitmqtutorial.orderservice.messaging.producer;

import com.edgareldy.springrabbitmqtutorial.common.event.OrderCreatedEvent;
import com.edgareldy.springrabbitmqtutorial.orderservice.config.RabbitMQConfig;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.Order;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.OrderPriority;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Publishes every message order-service sends to RabbitMQ once an order's
 * transaction has committed: the {@link OrderCreatedEvent} inventory-service
 * consumes to decrement stock, the same payload broadcast to the fanout
 * notification queues, and a copy sent to {@code order-cancellation-wait-queue}
 * with a per-message TTL. Called from {@code OrderServiceImpl.create} via
 * {@code TransactionSynchronizationManager}, never before the commit.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@Component
public class OrderEventProducer {

    private static final Logger log = LoggerFactory.getLogger(OrderEventProducer.class);

    private static final int STANDARD_MESSAGE_PRIORITY = 0;
    private static final int EXPRESS_MESSAGE_PRIORITY = 5;

    private final RabbitTemplate rabbitTemplate;
    private final long cancellationTtlMs;

    public OrderEventProducer(
            RabbitTemplate rabbitTemplate,
            @Value("${app.order-cancellation-ttl-ms:900000}") long cancellationTtlMs) {
        this.rabbitTemplate = rabbitTemplate;
        this.cancellationTtlMs = cancellationTtlMs;
    }

    public void publishOrderCreatedEvents(Order order) {
        OrderCreatedEvent event = toEvent(order);
        int messagePriority = order.getPriority() == OrderPriority.EXPRESS
                ? EXPRESS_MESSAGE_PRIORITY
                : STANDARD_MESSAGE_PRIORITY;

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.ORDER_EVENTS_EXCHANGE,
                RabbitMQConfig.ORDER_CREATED_ROUTING_KEY,
                event,
                message -> {
                    message.getMessageProperties().setPriority(messagePriority);
                    return message;
                });

        rabbitTemplate.convertAndSend(RabbitMQConfig.ORDER_NOTIFICATIONS_EXCHANGE, "", event);

        rabbitTemplate.convertAndSend(
                "", RabbitMQConfig.ORDER_CANCELLATION_WAIT_QUEUE, event, ttlPostProcessor());

        log.info("Published OrderCreatedEvent for order {}", order.getId());
    }

    private MessagePostProcessor ttlPostProcessor() {
        return message -> {
            message.getMessageProperties().setExpiration(String.valueOf(cancellationTtlMs));
            return message;
        };
    }

    private OrderCreatedEvent toEvent(Order order) {
        return new OrderCreatedEvent(
                order.getId(),
                order.getProduct().getId(),
                order.getQuantity(),
                order.getPriority().name());
    }
}
