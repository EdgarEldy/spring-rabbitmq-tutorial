package com.edgareldy.springrabbitmqtutorial.orderservice.messaging.consumer;

import com.edgareldy.springrabbitmqtutorial.common.event.OrderCreatedEvent;
import com.edgareldy.springrabbitmqtutorial.orderservice.config.RabbitMQConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Listens on {@code order-sms-notification-queue}, the other queue bound to
 * the {@code order-notifications-exchange} fanout exchange: the same
 * published message reaches this queue independently of
 * {@link EmailNotificationConsumer}. Only logs what an SMS channel would
 * send; no real SMS integration in this tutorial.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@Component
public class SmsNotificationConsumer {

    private static final Logger log = LoggerFactory.getLogger(SmsNotificationConsumer.class);

    @RabbitListener(queues = RabbitMQConfig.ORDER_SMS_NOTIFICATION_QUEUE)
    public void onOrderCreated(OrderCreatedEvent event) {
        log.info("[sms] Order {} placed: product {}, quantity {}, priority {}",
                event.orderId(), event.productId(), event.quantity(), event.priority());
    }
}
