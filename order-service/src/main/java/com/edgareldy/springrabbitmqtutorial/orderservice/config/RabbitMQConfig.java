package com.edgareldy.springrabbitmqtutorial.orderservice.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Declares every exchange and queue order-service owns: {@code order-events-exchange}
 * (topic, no queue bound here, that is inventory-service's job as the consumer),
 * {@code order-notifications-exchange} (fanout, broadcasting to two queues consumed
 * inside this same service), and the {@code order-cancellation-wait-queue}
 * (per-message TTL, no consumer) / {@code order-cancellation-exchange} /
 * {@code order-cancellation-queue} TTL+DLX topology used for delayed
 * auto-cancellation rather than error handling. Only {@code TopicExchange} and
 * {@code FanoutExchange} are used anywhere in this tutorial, never a plain
 * {@code DirectExchange}: a topic binding with a literal routing key already
 * behaves like a direct one.
 * <p>
 * {@code rabbitTemplate}'s reply timeout is also set here, for the optional
 * {@code StockCheckRpcClient} RPC demo: it only affects
 * {@code convertSendAndReceive}, the one synchronous call site in this
 * service, never the fire-and-forget {@code convertAndSend} calls
 * {@code OrderEventProducer} uses for the main, event-driven flow.
 * {@code stock-check-rpc-queue} itself is declared by inventory-service, the
 * consumer, exactly like {@code stock-decrement-queue}: this service only
 * needs the queue's name as a routing key on the default exchange.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@Configuration
public class RabbitMQConfig {

    private static final Logger log = LoggerFactory.getLogger(RabbitMQConfig.class);

    public static final String ORDER_EVENTS_EXCHANGE = "order-events-exchange";
    public static final String ORDER_CREATED_ROUTING_KEY = "order.created";

    public static final String ORDER_NOTIFICATIONS_EXCHANGE = "order-notifications-exchange";
    public static final String ORDER_EMAIL_NOTIFICATION_QUEUE = "order-email-notification-queue";
    public static final String ORDER_SMS_NOTIFICATION_QUEUE = "order-sms-notification-queue";

    public static final String ORDER_CANCELLATION_WAIT_QUEUE = "order-cancellation-wait-queue";
    public static final String ORDER_CANCELLATION_EXCHANGE = "order-cancellation-exchange";
    public static final String ORDER_CANCELLATION_QUEUE = "order-cancellation-queue";
    public static final String ORDER_CANCELLATION_ROUTING_KEY = "order.cancellation";

    @Bean
    public TopicExchange orderEventsExchange() {
        return new TopicExchange(ORDER_EVENTS_EXCHANGE);
    }

    @Bean
    public FanoutExchange orderNotificationsExchange() {
        return new FanoutExchange(ORDER_NOTIFICATIONS_EXCHANGE);
    }

    @Bean
    public Queue orderEmailNotificationQueue() {
        return new Queue(ORDER_EMAIL_NOTIFICATION_QUEUE, true);
    }

    @Bean
    public Queue orderSmsNotificationQueue() {
        return new Queue(ORDER_SMS_NOTIFICATION_QUEUE, true);
    }

    @Bean
    public Binding orderEmailNotificationBinding() {
        return BindingBuilder.bind(orderEmailNotificationQueue()).to(orderNotificationsExchange());
    }

    @Bean
    public Binding orderSmsNotificationBinding() {
        return BindingBuilder.bind(orderSmsNotificationQueue()).to(orderNotificationsExchange());
    }

    @Bean
    public TopicExchange orderCancellationExchange() {
        return new TopicExchange(ORDER_CANCELLATION_EXCHANGE);
    }

    @Bean
    public Queue orderCancellationWaitQueue() {
        return QueueBuilder.durable(ORDER_CANCELLATION_WAIT_QUEUE)
                .withArgument("x-dead-letter-exchange", ORDER_CANCELLATION_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", ORDER_CANCELLATION_ROUTING_KEY)
                .build();
    }

    @Bean
    public Queue orderCancellationQueue() {
        return new Queue(ORDER_CANCELLATION_QUEUE, true);
    }

    @Bean
    public Binding orderCancellationBinding() {
        return BindingBuilder.bind(orderCancellationQueue())
                .to(orderCancellationExchange())
                .with(ORDER_CANCELLATION_ROUTING_KEY);
    }

    @Bean
    public Jackson2JsonMessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(
            ConnectionFactory connectionFactory,
            Jackson2JsonMessageConverter converter,
            @Value("${app.stock-check-rpc-timeout-ms:2000}") long stockCheckRpcTimeoutMs) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(converter);
        template.setMandatory(true);
        template.setReplyTimeout(stockCheckRpcTimeoutMs);
        template.setConfirmCallback((correlationData, ack, cause) -> {
            if (!ack) {
                log.warn("RabbitMQ did not confirm message {}: {}", correlationData, cause);
            }
        });
        template.setReturnsCallback(returned -> log.warn(
                "Message returned as unroutable: exchange={}, routingKey={}, replyCode={}, replyText={}",
                returned.getExchange(), returned.getRoutingKey(), returned.getReplyCode(), returned.getReplyText()));
        return template;
    }
}
