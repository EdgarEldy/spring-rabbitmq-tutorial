package com.edgareldy.springrabbitmqtutorial.orderservice.messaging.rpc;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Messaging test for {@link StockCheckRpcClient} against a real broker started with
 * Testcontainers, the same lightweight style {@code OrderEventProducerTest} uses: a plain
 * {@link RabbitTemplate} wired by hand, no Spring context. {@code stock-check-rpc-queue} is
 * declared locally here the same way {@code OrderEventProducerTest} stands in for
 * inventory-service's own queue declarations, since this service never imports
 * inventory-service's config.
 * <p>
 * The live-reply scenario stands in for inventory-service's real {@code StockCheckRpcConsumer}
 * with {@link RabbitTemplate#receiveAndReply}, a single receive-process-reply cycle run on a
 * background thread, enough to answer exactly one RPC request without needing a full
 * {@code @RabbitListener} or a second service's Spring context. {@code receiveAndReply} defaults
 * to one immediate, non-blocking check, which would race the client's request instead of waiting
 * for it; the template's {@code receiveTimeout} is set to a bounded, blocking value so the
 * responder thread actually waits for the message to arrive. The timeout scenario runs no
 * responder at all, which is the externally observable equivalent of inventory-service's
 * listener being paused or unavailable: either way, no reply ever arrives, and the only thing
 * {@link StockCheckRpcClient} can tell is that it timed out, not why.
 * <p>
 * Created edgar.muhamyangabo on 12/24/26
 * Author : edgar.muhamyangabo
 * Date : 12/24/26
 * Project : spring-rabbitmq-tutorial
 */
@Testcontainers
class StockCheckRpcClientTest {

    @Container
    private static final RabbitMQContainer RABBIT_MQ_CONTAINER = new RabbitMQContainer("rabbitmq:3.13-management");

    private static final long SHORT_REPLY_TIMEOUT_MS = 1000L;
    private static final long RESPONDER_RECEIVE_TIMEOUT_MS = 5000L;

    private static CachingConnectionFactory connectionFactory;
    private static RabbitTemplate rabbitTemplate;
    private static StockCheckRpcClient client;

    @BeforeAll
    static void setUpBroker() {
        connectionFactory = new CachingConnectionFactory(RABBIT_MQ_CONTAINER.getHost());
        connectionFactory.setPort(RABBIT_MQ_CONTAINER.getAmqpPort());
        connectionFactory.setUsername(RABBIT_MQ_CONTAINER.getAdminUsername());
        connectionFactory.setPassword(RABBIT_MQ_CONTAINER.getAdminPassword());

        // Matches order-service's real jsonMessageConverter bean: default, unrestricted trusted
        // packages (java.util, java.lang), the same converter the production StockCheckRpcClient
        // relies on to decode inventory-service's Integer reply.
        rabbitTemplate = new RabbitTemplate(connectionFactory);
        rabbitTemplate.setMessageConverter(new Jackson2JsonMessageConverter());
        rabbitTemplate.setReplyTimeout(SHORT_REPLY_TIMEOUT_MS);
        // receiveAndReply defaults to a single, non-blocking basic.get (receiveTimeout 0): the
        // background responder thread in _01 could run that single check before the client's
        // request has even reached the queue and never retry. A bounded, blocking receiveTimeout
        // makes it actually wait for the message instead of racing it.
        rabbitTemplate.setReceiveTimeout(RESPONDER_RECEIVE_TIMEOUT_MS);

        AmqpAdmin amqpAdmin = new RabbitAdmin(connectionFactory);
        Queue queue = QueueBuilder.durable(StockCheckRpcClient.STOCK_CHECK_RPC_QUEUE).build();
        amqpAdmin.declareQueue(queue);

        client = new StockCheckRpcClient(rabbitTemplate);
    }

    @AfterEach
    void purgeQueueBetweenTests() {
        new RabbitAdmin(connectionFactory).purgeQueue(StockCheckRpcClient.STOCK_CHECK_RPC_QUEUE);
    }

    @AfterAll
    static void tearDownBroker() {
        connectionFactory.destroy();
    }

    @Test
    void _01_ShouldReturnLiveStock_WhenInventoryServiceReplies() throws InterruptedException {
        int liveStockQuantity = 42;
        Thread responder = new Thread(() -> rabbitTemplate.receiveAndReply(
                StockCheckRpcClient.STOCK_CHECK_RPC_QUEUE,
                (Long productId) -> liveStockQuantity));
        responder.start();

        int result = client.checkLiveStock(1L, 0);
        responder.join();

        assertThat(result).isEqualTo(liveStockQuantity);
    }

    @Test
    void _02_ShouldFallBackToCachedStock_WhenReplyTimesOut() {
        // No responder is started: this is the externally observable equivalent of
        // inventory-service's listener being paused or unreachable.
        int cachedStockQuantity = 7;

        int result = client.checkLiveStock(1L, cachedStockQuantity);

        assertThat(result).isEqualTo(cachedStockQuantity);
    }
}
