package com.edgareldy.springrabbitmqtutorial.inventoryservice.messaging.consumer;

import static org.assertj.core.api.Assertions.assertThat;

import com.edgareldy.springrabbitmqtutorial.common.event.OrderCreatedEvent;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.config.RabbitMQConfig;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.entity.Stock;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.repository.StockRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.amqp.rabbit.listener.MessageListenerContainer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Messaging test for {@link OrderEventConsumer}, booting the real Spring
 * context against a Testcontainers PostgreSQL and a Testcontainers
 * RabbitMQ: the nominal path, where a published {@code OrderCreatedEvent}
 * is consumed and decrements stock through the real listener/manual-ack
 * pipeline, the dead-letter path, where a decrement that would go negative
 * exhausts {@code RabbitMQConfig}'s retry advice and the message lands on
 * {@code order-events-dlq} with stock left untouched, and the priority path,
 * where an {@code EXPRESS} message queued behind several {@code STANDARD}
 * ones is still offered first once there is a backlog, since
 * {@code stock-decrement-queue} is a classic queue with {@code x-max-priority}.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
@TestMethodOrder(MethodOrderer.MethodName.class)
class OrderEventConsumerTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES_CONTAINER = new PostgreSQLContainer<>("postgres:16");

    @Container
    private static final RabbitMQContainer RABBIT_MQ_CONTAINER = new RabbitMQContainer("rabbitmq:3.13-management");

    @DynamicPropertySource
    static void registerDynamicProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES_CONTAINER::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES_CONTAINER::getUsername);
        registry.add("spring.datasource.password", POSTGRES_CONTAINER::getPassword);
        registry.add("spring.rabbitmq.host", RABBIT_MQ_CONTAINER::getHost);
        registry.add("spring.rabbitmq.port", RABBIT_MQ_CONTAINER::getAmqpPort);
        registry.add("spring.rabbitmq.username", RABBIT_MQ_CONTAINER::getAdminUsername);
        registry.add("spring.rabbitmq.password", RABBIT_MQ_CONTAINER::getAdminPassword);
    }

    private static final int STANDARD_MESSAGE_PRIORITY = 0;
    private static final int EXPRESS_MESSAGE_PRIORITY = 5;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private StockRepository stockRepository;

    @Autowired
    private RabbitListenerEndpointRegistry listenerRegistry;

    @Test
    void _01_ShouldDecrementStockAndAck_WhenOrderCreatedEventConsumed() {
        // product id 1 is seeded by V1__init_schema.sql with a stock_quantity of 100.
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.ORDER_EVENTS_EXCHANGE,
                RabbitMQConfig.ORDER_CREATED_ROUTING_KEY,
                new OrderCreatedEvent(1L, 1L, 5, "STANDARD"));

        Stock decremented = awaitStockQuantity(1L, 95);

        assertThat(decremented.getStockQuantity()).isEqualTo(95);
    }

    @Test
    void _02_ShouldDeadLetterEvent_WhenDecrementWouldGoNegative() {
        // OrderEventDlqConsumer is a live listener on the same queue this test reads from: its
        // container is paused first so the test's own receive wins the race for the message
        // instead of the application's listener consuming and acking it first.
        MessageListenerContainer dlqContainer =
                listenerRegistry.getListenerContainer(OrderEventDlqConsumer.LISTENER_ID);
        dlqContainer.stop();
        try {
            // product id 2 is seeded with a stock_quantity of 50: a decrement of 999 can never
            // succeed, so every retry attempt fails the same way before the message is rejected
            // without requeue and routed to order-events-dlq by RabbitMQConfig's DLX topology.
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.ORDER_EVENTS_EXCHANGE,
                    RabbitMQConfig.ORDER_CREATED_ROUTING_KEY,
                    new OrderCreatedEvent(2L, 2L, 999, "STANDARD"));

            Object deadLettered = rabbitTemplate.receiveAndConvert(RabbitMQConfig.ORDER_EVENTS_DLQ, 15000);

            assertThat(deadLettered).isInstanceOf(OrderCreatedEvent.class);
            OrderCreatedEvent event = (OrderCreatedEvent) deadLettered;
            assertThat(event.orderId()).isEqualTo(2L);
            assertThat(event.quantity()).isEqualTo(999);

            Stock unchanged = stockRepository.findByProductId(2L).orElseThrow();
            assertThat(unchanged.getStockQuantity()).isEqualTo(50);
        } finally {
            dlqContainer.start();
        }
    }

    @Test
    void _03_ShouldDeliverExpressBeforeStandard_WhenBacklogExists() {
        // product id 3 is seeded with a stock_quantity of 25, untouched by the earlier tests.
        MessageListenerContainer container = listenerRegistry.getListenerContainer(OrderEventConsumer.LISTENER_ID);
        container.stop();
        try {
            for (int i = 0; i < 3; i++) {
                publishWithPriority(
                        new OrderCreatedEvent(300L + i, 3L, 1, "STANDARD"), STANDARD_MESSAGE_PRIORITY);
            }
            publishWithPriority(new OrderCreatedEvent(310L, 3L, 1, "EXPRESS"), EXPRESS_MESSAGE_PRIORITY);

            Message first = rabbitTemplate.receive(RabbitMQConfig.STOCK_DECREMENT_QUEUE, 5000);
            assertThat(first).isNotNull();
            OrderCreatedEvent firstEvent =
                    (OrderCreatedEvent) rabbitTemplate.getMessageConverter().fromMessage(first);
            // Published last but at a higher priority: delivered first once the queue has a backlog.
            assertThat(firstEvent.orderId()).isEqualTo(310L);

            // Drain the three remaining STANDARD messages so none of them leak into the next test
            // once the container restarts.
            for (int i = 0; i < 3; i++) {
                rabbitTemplate.receive(RabbitMQConfig.STOCK_DECREMENT_QUEUE, 2000);
            }
        } finally {
            container.start();
        }
    }

    private void publishWithPriority(OrderCreatedEvent event, int priority) {
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.ORDER_EVENTS_EXCHANGE,
                RabbitMQConfig.ORDER_CREATED_ROUTING_KEY,
                event,
                message -> {
                    message.getMessageProperties().setPriority(priority);
                    return message;
                });
    }

    private Stock awaitStockQuantity(Long productId, int expectedQuantity) {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(10));
        while (Instant.now().isBefore(deadline)) {
            Optional<Stock> stock = stockRepository.findByProductId(productId);
            if (stock.isPresent() && stock.get().getStockQuantity() == expectedQuantity) {
                return stock.get();
            }
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        throw new AssertionError(
                "Stock for product " + productId + " never reached quantity " + expectedQuantity);
    }
}
