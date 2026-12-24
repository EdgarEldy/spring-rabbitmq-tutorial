package com.edgareldy.springrabbitmqtutorial.inventoryservice.messaging.consumer;

import static org.assertj.core.api.Assertions.assertThat;

import com.edgareldy.springrabbitmqtutorial.common.event.OrderCreatedEvent;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.config.RabbitMQConfig;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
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
 * Messaging test for {@link OrderEventDlqConsumer} on its own: a message
 * landing directly on {@code order-events-dlq} (simulating what
 * {@code stock-decrement-queue}'s dead-lettering produces) is consumed and
 * acknowledged by the live listener, draining the queue, rather than just
 * verified present as in {@link OrderEventConsumerTest}'s dead-letter
 * scenario, where the same listener's container is deliberately paused so
 * the test's own receive can inspect the message first.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class OrderEventDlqConsumerTest {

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

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private AmqpAdmin amqpAdmin;

    @Test
    void _01_ShouldConsumeAndAckMessage_WhenDeadLetteredDirectly() {
        // Published straight to the DLX, the same way stock-decrement-queue's own
        // x-dead-letter-exchange/x-dead-letter-routing-key arguments route a message here,
        // without needing to exhaust OrderEventConsumer's retries first.
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.ORDER_EVENTS_DLX,
                RabbitMQConfig.ORDER_EVENTS_DLQ_ROUTING_KEY,
                new OrderCreatedEvent(999L, 1L, 1, "STANDARD"));

        awaitQueueEmpty(RabbitMQConfig.ORDER_EVENTS_DLQ);
    }

    private void awaitQueueEmpty(String queueName) {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(10));
        while (Instant.now().isBefore(deadline)) {
            QueueInformation info = amqpAdmin.getQueueInfo(queueName);
            if (info != null && info.getMessageCount() == 0) {
                return;
            }
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        throw new AssertionError("Queue " + queueName + " was never drained by its listener");
    }

    @Test
    void _02_ShouldLeaveQueueEmpty_AfterConsumption() {
        // A second, independent message confirms the listener keeps consuming normally
        // rather than having drained the queue by some one-off side effect in test 1.
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.ORDER_EVENTS_DLX,
                RabbitMQConfig.ORDER_EVENTS_DLQ_ROUTING_KEY,
                new OrderCreatedEvent(998L, 2L, 1, "EXPRESS"));

        awaitQueueEmpty(RabbitMQConfig.ORDER_EVENTS_DLQ);

        assertThat(amqpAdmin.getQueueInfo(RabbitMQConfig.ORDER_EVENTS_DLQ).getMessageCount()).isZero();
    }
}
