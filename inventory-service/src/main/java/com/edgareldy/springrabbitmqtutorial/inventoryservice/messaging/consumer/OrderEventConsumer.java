package com.edgareldy.springrabbitmqtutorial.inventoryservice.messaging.consumer;

import com.edgareldy.springrabbitmqtutorial.common.event.OrderCreatedEvent;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.config.RabbitMQConfig;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.service.StockService;
import com.rabbitmq.client.Channel;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

/**
 * Listens on {@code stock-decrement-queue} and decrements the authoritative
 * stock for every {@link OrderCreatedEvent}. Acknowledges manually, only
 * after {@link StockService#decrementStock} returns successfully: the
 * listener container's retry advice (see {@code RabbitMQConfig}) retries a
 * failing delivery a bounded number of times with backoff before rejecting
 * it without requeue, at which point RabbitMQ dead-letters it rather than
 * redelivering it here again. This method is never itself responsible for
 * acking on failure: letting the exception propagate is what lets the retry
 * advice and {@code RejectAndDontRequeueRecoverer} do their job. The listener
 * is given an explicit {@code id} so a test can pause its container through
 * {@code RabbitListenerEndpointRegistry} to build up a priority backlog
 * without the listener draining it first.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@Component
@RequiredArgsConstructor
public class OrderEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderEventConsumer.class);

    public static final String LISTENER_ID = "stockDecrementListener";

    private final StockService stockService;

    @RabbitListener(id = LISTENER_ID, queues = RabbitMQConfig.STOCK_DECREMENT_QUEUE)
    public void onOrderCreated(
            OrderCreatedEvent event,
            Channel channel,
            @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {
        stockService.decrementStock(event.productId(), event.quantity());
        channel.basicAck(deliveryTag, false);
        log.info("Decremented stock for product {} by {} units (order {})",
                event.productId(), event.quantity(), event.orderId());
    }
}
