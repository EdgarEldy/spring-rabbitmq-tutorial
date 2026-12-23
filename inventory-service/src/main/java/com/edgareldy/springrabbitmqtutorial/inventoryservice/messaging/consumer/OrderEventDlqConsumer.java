package com.edgareldy.springrabbitmqtutorial.inventoryservice.messaging.consumer;

import com.edgareldy.springrabbitmqtutorial.common.event.OrderCreatedEvent;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.config.RabbitMQConfig;
import com.rabbitmq.client.Channel;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Headers;
import org.springframework.stereotype.Component;

/**
 * Listens on {@code order-events-dlq}, the dead-letter target of
 * {@code stock-decrement-queue} once {@code OrderEventConsumer}'s retries are
 * exhausted. Logs the final failure, including the {@code x-death} header
 * RabbitMQ attaches on every dead-lettered message, so a stuck or malformed
 * event is visible instead of silently vanishing. Does not attempt to
 * reprocess the event: a negative decrement, for example, would never
 * succeed on retry, so resurrecting it here would only repeat the failure.
 * Acknowledges manually like every other listener in this service, since it
 * shares the same manual-ack container factory; failing to ack here would
 * leave the message redelivered forever instead of just logged once. The
 * listener is given an explicit {@code id} so a test can pause its
 * container through {@code RabbitListenerEndpointRegistry} and inspect a
 * dead-lettered message directly before this listener's own ack removes it.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@Component
public class OrderEventDlqConsumer {

    public static final String LISTENER_ID = "orderEventsDlqListener";

    private static final Logger log = LoggerFactory.getLogger(OrderEventDlqConsumer.class);

    @RabbitListener(id = LISTENER_ID, queues = RabbitMQConfig.ORDER_EVENTS_DLQ)
    public void onOrderEventDeadLettered(
            OrderCreatedEvent event,
            @Headers Map<String, Object> headers,
            Channel channel,
            @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {
        Object xDeath = headers.get("x-death");
        log.error("Order event permanently failed for order {} (product {}, quantity {}): x-death={}",
                event.orderId(), event.productId(), event.quantity(), describeXDeath(xDeath));
        channel.basicAck(deliveryTag, false);
    }

    private String describeXDeath(Object xDeath) {
        if (xDeath instanceof List<?> entries && !entries.isEmpty()) {
            return entries.toString();
        }
        return "unavailable";
    }
}
