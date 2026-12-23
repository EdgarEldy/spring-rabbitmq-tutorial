package com.edgareldy.springrabbitmqtutorial.orderservice.messaging.consumer;

import com.edgareldy.springrabbitmqtutorial.common.event.OrderCreatedEvent;
import com.edgareldy.springrabbitmqtutorial.orderservice.config.RabbitMQConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Listens on {@code order-email-notification-queue}, one of the two queues
 * bound to the {@code order-notifications-exchange} fanout exchange. Only
 * logs what an email channel would send; no real mail integration in this
 * tutorial.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@Component
public class EmailNotificationConsumer {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationConsumer.class);

    @RabbitListener(queues = RabbitMQConfig.ORDER_EMAIL_NOTIFICATION_QUEUE)
    public void onOrderCreated(OrderCreatedEvent event) {
        log.info("[email] Order {} placed: product {}, quantity {}, priority {}",
                event.orderId(), event.productId(), event.quantity(), event.priority());
    }
}
