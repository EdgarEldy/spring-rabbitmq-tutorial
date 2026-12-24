package com.edgareldy.springrabbitmqtutorial.orderservice.messaging.rpc;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * Optional request/reply (RPC) demo, kept deliberately off the main order flow: everywhere
 * else in this tutorial, {@code order-service} only ever reads its own cached
 * {@code Product.stockQuantity} to decide whether to accept an order, and the staleness between
 * that cache and inventory-service's authoritative count is an accepted, explicitly documented
 * trade-off (see the README's "Why only two services" section) of staying event-driven-only.
 * This class exists only to make the alternative concrete: {@link #checkLiveStock} calls
 * inventory-service's {@code StockCheckRpcConsumer} synchronously over AMQP using
 * {@code RabbitTemplate.convertSendAndReceive}, which relies on RabbitMQ's direct reply-to
 * pseudo-queue ({@code amq.rabbitmq.reply-to}) so no temporary reply queue needs declaring or
 * cleaning up by hand. Nothing in {@code OrderServiceImpl.create} calls this: wiring it into the
 * main flow would replace the cached check this tutorial is built around, exactly what the
 * README says this bonus must not do.
 * <p>
 * A live check reintroduces the two costs an event-driven design avoids: synchronous coupling
 * (this call blocks until inventory-service answers or the reply times out) and a timeout/fallback
 * story of its own. {@link #checkLiveStock} falls back to the caller-supplied cached value,
 * rather than throwing, whenever the reply times out ({@code RabbitMQConfig}'s
 * {@code app.stock-check-rpc-timeout-ms}, 2 seconds by default) or the broker call itself fails,
 * so a struggling or unreachable inventory-service degrades this optional check to exactly what
 * the rest of the tutorial already does by default, instead of failing the caller outright.
 * <p>
 * Created edgar.muhamyangabo on 12/24/26
 * Author : edgar.muhamyangabo
 * Date : 12/24/26
 * Project : spring-rabbitmq-tutorial
 */
@Component
public class StockCheckRpcClient {

    private static final Logger log = LoggerFactory.getLogger(StockCheckRpcClient.class);

    /**
     * Declared by inventory-service, the consumer, exactly like {@code stock-decrement-queue}:
     * this client only needs the queue's name as a routing key on the default exchange, never
     * inventory-service's own config class. Unlike the topic-exchange based flows elsewhere in
     * this tutorial, where the producer never needs to know a consumer-declared queue's name at
     * all, direct reply-to RPC has no exchange indirection: the two literal
     * {@code "stock-check-rpc-queue"} constants (this one and inventory-service's
     * {@code RabbitMQConfig.STOCK_CHECK_RPC_QUEUE}) are an implicit contract between the two
     * services that only a real cross-service integration test could catch if they ever drifted
     * apart, which {@code feature/integration} does not cover for this optional bonus.
     */
    public static final String STOCK_CHECK_RPC_QUEUE = "stock-check-rpc-queue";

    private final RabbitTemplate rabbitTemplate;

    public StockCheckRpcClient(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    /**
     * Asks inventory-service for the live stock quantity of {@code productId}, falling back to
     * {@code cachedStockQuantity} if the reply does not arrive within the configured timeout, or
     * if the request itself cannot be sent.
     */
    public int checkLiveStock(Long productId, int cachedStockQuantity) {
        try {
            Object reply = rabbitTemplate.convertSendAndReceive("", STOCK_CHECK_RPC_QUEUE, productId);
            if (reply instanceof Integer liveStockQuantity) {
                return liveStockQuantity;
            }
            log.warn("Stock check RPC for product {} got no reply within the timeout; "
                    + "falling back to the cached quantity {}", productId, cachedStockQuantity);
            return cachedStockQuantity;
        } catch (AmqpException ex) {
            log.warn("Stock check RPC for product {} failed; falling back to the cached quantity {}: {}",
                    productId, cachedStockQuantity, ex.getMessage());
            return cachedStockQuantity;
        }
    }
}
