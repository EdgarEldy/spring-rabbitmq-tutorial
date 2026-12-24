package com.edgareldy.springrabbitmqtutorial.inventoryservice.messaging.consumer;

import static org.assertj.core.api.Assertions.assertThat;

import com.edgareldy.springrabbitmqtutorial.inventoryservice.config.RabbitMQConfig;
import org.junit.jupiter.api.Test;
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
 * Messaging test for {@link StockCheckRpcConsumer}, booting the real Spring context against a
 * Testcontainers PostgreSQL and a Testcontainers RabbitMQ: proves a request on
 * {@code stock-check-rpc-queue} gets the live {@code stock_quantity} back, the half of the RPC
 * demo this service owns. The other half, order-service's {@code StockCheckRpcClient} falling
 * back to its cached value on timeout, is tested on that service's own side instead, since that
 * is where the fallback logic actually lives.
 * <p>
 * Created edgar.muhamyangabo on 12/24/26
 * Author : edgar.muhamyangabo
 * Date : 12/24/26
 * Project : spring-rabbitmq-tutorial
 */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class StockCheckRpcConsumerTest {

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

    @Test
    void _01_ShouldReturnLiveStockQuantity_WhenProductExists() {
        // product id 1 is seeded by V1__init_schema.sql with a stock_quantity of 100.
        Object reply = rabbitTemplate.convertSendAndReceive("", RabbitMQConfig.STOCK_CHECK_RPC_QUEUE, 1L);

        assertThat(reply).isEqualTo(100);
    }
}
