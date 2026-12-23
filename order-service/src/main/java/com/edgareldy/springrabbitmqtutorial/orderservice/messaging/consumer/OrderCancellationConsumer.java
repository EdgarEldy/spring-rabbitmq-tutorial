package com.edgareldy.springrabbitmqtutorial.orderservice.messaging.consumer;

import com.edgareldy.springrabbitmqtutorial.common.event.OrderCreatedEvent;
import com.edgareldy.springrabbitmqtutorial.orderservice.config.RabbitMQConfig;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.Order;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.OrderStatus;
import com.edgareldy.springrabbitmqtutorial.orderservice.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Listens on {@code order-cancellation-queue}, the dead-letter target of
 * {@code order-cancellation-wait-queue} once a message's TTL expires. Has no
 * connection to error handling: this is the TTL+DLX pattern used as a
 * delayed scheduler, auto-cancelling an order that is still
 * {@link OrderStatus#PENDING} once the delay has passed, and no-opping
 * otherwise.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@Component
@RequiredArgsConstructor
public class OrderCancellationConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderCancellationConsumer.class);

    private final OrderRepository orderRepository;

    @RabbitListener(queues = RabbitMQConfig.ORDER_CANCELLATION_QUEUE)
    @Transactional
    public void onCancellationDelayExpired(OrderCreatedEvent event) {
        Order order = orderRepository.findById(event.orderId()).orElse(null);
        if (order == null) {
            log.warn("Cancellation delay expired for unknown order {}", event.orderId());
            return;
        }
        if (order.getStatus() != OrderStatus.PENDING) {
            return;
        }
        order.setStatus(OrderStatus.CANCELLED);
        orderRepository.save(order);
        log.info("Order {} auto-cancelled after cancellation delay", order.getId());
    }
}
