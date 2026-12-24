package com.edgareldy.springrabbitmqtutorial.orderservice.messaging.producer;

import static org.assertj.core.api.Assertions.assertThat;

import com.edgareldy.springrabbitmqtutorial.common.event.OrderCreatedEvent;
import com.edgareldy.springrabbitmqtutorial.orderservice.config.RabbitMQConfig;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.Customer;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.Order;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.OrderPriority;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.Product;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Messaging test for {@link OrderEventProducer} against a real broker
 * started with Testcontainers: the {@code OrderCreatedEvent} published to
 * {@code order-events-exchange}, its fanout delivery to both notification
 * queues, and the TTL+DLX cancellation path, where the message only reaches
 * {@code order-cancellation-queue} once its wait-queue expiration has fired,
 * never before.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@Testcontainers
class OrderEventProducerTest {

    @Container
    private static final RabbitMQContainer RABBIT_MQ_CONTAINER = new RabbitMQContainer("rabbitmq:3.13-management");

    private static final String STOCK_DECREMENT_TEST_QUEUE = "order-events-producer-test-queue";
    private static final long SHORT_CANCELLATION_TTL_MS = 500L;

    private static CachingConnectionFactory connectionFactory;
    private static AmqpAdmin amqpAdmin;
    private static RabbitTemplate rabbitTemplate;
    private static OrderEventProducer standardProducer;
    private static OrderEventProducer shortTtlProducer;

    @BeforeAll
    static void setUpBroker() {
        connectionFactory = new CachingConnectionFactory(RABBIT_MQ_CONTAINER.getHost());
        connectionFactory.setPort(RABBIT_MQ_CONTAINER.getAmqpPort());
        connectionFactory.setUsername(RABBIT_MQ_CONTAINER.getAdminUsername());
        connectionFactory.setPassword(RABBIT_MQ_CONTAINER.getAdminPassword());

        // The listener-inferred conversion hint production code relies on does not apply to
        // this test's ad hoc polling receive, so the JSON type header is used instead: trust
        // the one package that header can ever name here.
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter();
        ((DefaultJackson2JavaTypeMapper) converter.getJavaTypeMapper())
                .setTrustedPackages("com.edgareldy.springrabbitmqtutorial.common.event");

        rabbitTemplate = new RabbitTemplate(connectionFactory);
        rabbitTemplate.setMessageConverter(converter);

        declareTopology();

        standardProducer = new OrderEventProducer(rabbitTemplate, 900_000L);
        shortTtlProducer = new OrderEventProducer(rabbitTemplate, SHORT_CANCELLATION_TTL_MS);
    }

    @AfterAll
    static void tearDownBroker() {
        connectionFactory.destroy();
    }

    @BeforeEach
    void purgeQueuesBetweenTests() {
        // Every publishOrderCreatedEvents call fans out to all of these queues regardless of
        // which test triggered it: purging first keeps each test's assertions about its own
        // message instead of one left over by a previous test.
        amqpAdmin.purgeQueue(STOCK_DECREMENT_TEST_QUEUE);
        amqpAdmin.purgeQueue(RabbitMQConfig.ORDER_EMAIL_NOTIFICATION_QUEUE);
        amqpAdmin.purgeQueue(RabbitMQConfig.ORDER_SMS_NOTIFICATION_QUEUE);
        amqpAdmin.purgeQueue(RabbitMQConfig.ORDER_CANCELLATION_WAIT_QUEUE);
        amqpAdmin.purgeQueue(RabbitMQConfig.ORDER_CANCELLATION_QUEUE);
    }

    private static void declareTopology() {
        RabbitMQConfig config = new RabbitMQConfig();
        amqpAdmin = new RabbitAdmin(connectionFactory);

        amqpAdmin.declareExchange(config.orderEventsExchange());
        amqpAdmin.declareExchange(config.orderNotificationsExchange());
        amqpAdmin.declareQueue(config.orderEmailNotificationQueue());
        amqpAdmin.declareQueue(config.orderSmsNotificationQueue());
        amqpAdmin.declareBinding(BindingBuilder.bind(config.orderEmailNotificationQueue())
                .to(config.orderNotificationsExchange()));
        amqpAdmin.declareBinding(BindingBuilder.bind(config.orderSmsNotificationQueue())
                .to(config.orderNotificationsExchange()));

        amqpAdmin.declareExchange(config.orderCancellationExchange());
        amqpAdmin.declareQueue(config.orderCancellationWaitQueue());
        amqpAdmin.declareQueue(config.orderCancellationQueue());
        amqpAdmin.declareBinding(BindingBuilder.bind(config.orderCancellationQueue())
                .to(config.orderCancellationExchange())
                .with(RabbitMQConfig.ORDER_CANCELLATION_ROUTING_KEY));

        // order-events-exchange has no queue bound in production: inventory-service owns that
        // binding. A dedicated, test-only queue stands in for stock-decrement-queue here.
        Queue testQueue = QueueBuilder.durable(STOCK_DECREMENT_TEST_QUEUE).build();
        amqpAdmin.declareQueue(testQueue);
        amqpAdmin.declareBinding(BindingBuilder.bind(testQueue)
                .to(config.orderEventsExchange())
                .with(RabbitMQConfig.ORDER_CREATED_ROUTING_KEY));
    }

    private Order sampleOrder(OrderPriority priority) {
        Customer customer = Customer.builder().id(1L).build();
        Product product = Product.builder().id(10L).build();
        return Order.builder()
                .id(100L)
                .customer(customer)
                .product(product)
                .quantity(3)
                .priority(priority)
                .build();
    }

    @Test
    void _01_ShouldPublishOrderCreatedEventToOrderEventsExchange_WhenOrderPublished() {
        Order order = sampleOrder(OrderPriority.EXPRESS);

        standardProducer.publishOrderCreatedEvents(order);

        Message message = rabbitTemplate.receive(STOCK_DECREMENT_TEST_QUEUE, 5000);
        assertThat(message).isNotNull();
        OrderCreatedEvent event = (OrderCreatedEvent) rabbitTemplate.getMessageConverter().fromMessage(message);
        assertThat(event.orderId()).isEqualTo(100L);
        assertThat(event.productId()).isEqualTo(10L);
        assertThat(event.quantity()).isEqualTo(3);
        assertThat(event.priority()).isEqualTo("EXPRESS");
        assertThat(message.getMessageProperties().getPriority()).isEqualTo(5);
    }

    @Test
    void _02_ShouldBroadcastToBothNotificationQueues_WhenOrderPublished() {
        Order order = sampleOrder(OrderPriority.STANDARD);

        standardProducer.publishOrderCreatedEvents(order);

        OrderCreatedEvent emailEvent = (OrderCreatedEvent) rabbitTemplate.receiveAndConvert(
                RabbitMQConfig.ORDER_EMAIL_NOTIFICATION_QUEUE, 5000);
        OrderCreatedEvent smsEvent = (OrderCreatedEvent) rabbitTemplate.receiveAndConvert(
                RabbitMQConfig.ORDER_SMS_NOTIFICATION_QUEUE, 5000);

        assertThat(emailEvent).isNotNull();
        assertThat(emailEvent.orderId()).isEqualTo(100L);
        assertThat(smsEvent).isNotNull();
        assertThat(smsEvent.orderId()).isEqualTo(100L);
    }

    @Test
    void _03_ShouldReachCancellationQueueOnlyAfterWaitQueueExpires() {
        Order order = sampleOrder(OrderPriority.STANDARD);

        shortTtlProducer.publishOrderCreatedEvents(order);

        Object tooEarly = rabbitTemplate.receiveAndConvert(RabbitMQConfig.ORDER_CANCELLATION_QUEUE, 100);
        assertThat(tooEarly).isNull();

        OrderCreatedEvent event = (OrderCreatedEvent) rabbitTemplate.receiveAndConvert(
                RabbitMQConfig.ORDER_CANCELLATION_QUEUE, 5000);
        assertThat(event).isNotNull();
        assertThat(event.orderId()).isEqualTo(100L);
    }
}
