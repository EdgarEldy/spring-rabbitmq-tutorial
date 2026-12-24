package com.edgareldy.springrabbitmqtutorial.inventoryservice.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.AcknowledgeMode;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.retry.backoff.ExponentialBackOffPolicy;
import org.springframework.retry.interceptor.RetryOperationsInterceptor;

/**
 * Declares the consumer-side topology inventory-service owns:
 * {@code stock-decrement-queue}, a classic durable queue with
 * {@code x-max-priority} (10 levels) bound to order-service's
 * {@code order-events-exchange} on {@code order.created}, plus its
 * dead-letter target {@code order-events-dlx}/{@code order-events-dlq}.
 * Queues and bindings live here, the consumer, rather than on the producer:
 * order-service only ever needs to know the exchange's name. The listener
 * container factory uses manual acknowledgement with a low prefetch and a
 * bounded retry with backoff, ending in a {@link MessageRecoverer} that
 * rejects the message without requeue, which RabbitMQ then routes to the
 * DLX instead of retrying forever.
 * <p>
 * The recoverer is a custom lambda rather than the stock
 * {@code RejectAndDontRequeueRecoverer}: that class throws
 * {@code AmqpRejectAndDontRequeueException} with its {@code rejectManual}
 * flag left {@code false}, and with {@code AcknowledgeMode.MANUAL} the
 * container only performs the native {@code basicReject} automatically when
 * that flag is {@code true} (see {@code ContainerUtils.isRejectManual}); left
 * {@code false}, the message would stay neither acked nor rejected and
 * eventually just get silently requeued once the channel closes, never
 * reaching the DLQ at all. Throwing with {@code rejectManual=true} here is
 * what actually makes the retries-exhausted-then-dead-letter path work under
 * manual acknowledgement.
 * <p>
 * {@code stock-decrement-queue} is deliberately a classic queue, not a
 * quorum queue, even though quorum queues are RabbitMQ's modern
 * recommendation for durability: {@code x-max-priority} is a classic-queue-only
 * feature, rejected outright by a real broker on a quorum queue
 * ({@code PRECONDITION_FAILED}, verified against RabbitMQ 3.13). Between the
 * two concepts this queue was meant to demonstrate, priority ordering under
 * backlog has the more concrete, already-wired-up payoff here, since
 * {@code OrderEventProducer} (order-service) already sets the AMQP message
 * priority from {@code Order.priority}; the quorum/Raft-replication durability
 * story is still demonstrated elsewhere conceptually, just not achievable on
 * this specific queue alongside priority.
 * <p>
 * {@code stock-check-rpc-queue} backs the optional request/reply (RPC) demo
 * (see {@code StockCheckRpcConsumer}): a plain classic queue with no DLX,
 * since a short-lived synchronous request that is never answered simply
 * leaves the caller to time out and fall back, rather than needing a retry
 * or dead-letter story of its own. It is served by its own, much simpler
 * {@code rpcRabbitListenerContainerFactory} (default auto-acknowledge mode,
 * no retry advice) instead of the manual-ack/retry factory above, which
 * exists specifically for the at-least-once stock decrement path and would
 * be the wrong fit here. {@code jsonMessageConverter} additionally trusts
 * {@code java.lang} so a plain {@code Long}/{@code Integer} RPC payload
 * deserializes without needing a shared request/response type in
 * {@code common-lib}, which would break the rule that
 * {@code OrderCreatedEvent} is the only cross-service message contract.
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

    public static final String STOCK_DECREMENT_QUEUE = "stock-decrement-queue";
    public static final int MAX_PRIORITY = 10;

    public static final String ORDER_EVENTS_DLX = "order-events-dlx";
    public static final String ORDER_EVENTS_DLQ = "order-events-dlq";
    public static final String ORDER_EVENTS_DLQ_ROUTING_KEY = "order.created.dlq";

    public static final String STOCK_CHECK_RPC_QUEUE = "stock-check-rpc-queue";

    private static final int RETRY_MAX_ATTEMPTS = 3;
    private static final long RETRY_INITIAL_INTERVAL_MS = 500L;
    private static final double RETRY_MULTIPLIER = 2.0;
    private static final long RETRY_MAX_INTERVAL_MS = 5000L;
    private static final int PREFETCH_COUNT = 5;

    @Bean
    public TopicExchange orderEventsExchange() {
        return new TopicExchange(ORDER_EVENTS_EXCHANGE);
    }

    @Bean
    public Queue stockDecrementQueue() {
        return QueueBuilder.durable(STOCK_DECREMENT_QUEUE)
                .withArgument("x-max-priority", MAX_PRIORITY)
                .withArgument("x-dead-letter-exchange", ORDER_EVENTS_DLX)
                .withArgument("x-dead-letter-routing-key", ORDER_EVENTS_DLQ_ROUTING_KEY)
                .build();
    }

    @Bean
    public Binding stockDecrementBinding() {
        return BindingBuilder.bind(stockDecrementQueue())
                .to(orderEventsExchange())
                .with(ORDER_CREATED_ROUTING_KEY);
    }

    @Bean
    public TopicExchange orderEventsDlx() {
        return new TopicExchange(ORDER_EVENTS_DLX);
    }

    @Bean
    public Queue orderEventsDlq() {
        return QueueBuilder.durable(ORDER_EVENTS_DLQ).build();
    }

    @Bean
    public Binding orderEventsDlqBinding() {
        return BindingBuilder.bind(orderEventsDlq())
                .to(orderEventsDlx())
                .with(ORDER_EVENTS_DLQ_ROUTING_KEY);
    }

    @Bean
    public Queue stockCheckRpcQueue() {
        return QueueBuilder.durable(STOCK_CHECK_RPC_QUEUE).build();
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rpcRabbitListenerContainerFactory(
            ConnectionFactory connectionFactory,
            Jackson2JsonMessageConverter converter) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(converter);
        return factory;
    }

    @Bean
    public Jackson2JsonMessageConverter jsonMessageConverter() {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter();
        // order-service's producer sets the __TypeId__ header to the fully-qualified
        // OrderCreatedEvent class name; that is the one common-lib package every production
        // message needs trusting for. java.lang is also trusted so the optional RPC demo's
        // plain Long/Integer request and reply deserialize too, without a shared type.
        ((DefaultJackson2JavaTypeMapper) converter.getJavaTypeMapper())
                .setTrustedPackages("com.edgareldy.springrabbitmqtutorial.common.event", "java.lang");
        return converter;
    }

    @Bean
    public RetryOperationsInterceptor retryInterceptor() {
        ExponentialBackOffPolicy backOffPolicy = new ExponentialBackOffPolicy();
        backOffPolicy.setInitialInterval(RETRY_INITIAL_INTERVAL_MS);
        backOffPolicy.setMultiplier(RETRY_MULTIPLIER);
        backOffPolicy.setMaxInterval(RETRY_MAX_INTERVAL_MS);

        return RetryInterceptorBuilder.stateless()
                .maxAttempts(RETRY_MAX_ATTEMPTS)
                .backOffPolicy(backOffPolicy)
                .recoverer(manualAckRejectAndDontRequeueRecoverer())
                .build();
    }

    private MessageRecoverer manualAckRejectAndDontRequeueRecoverer() {
        return (message, cause) -> {
            log.warn("Retries exhausted for message {}: {}", message, cause.getMessage());
            throw new AmqpRejectAndDontRequeueException("Retries exhausted", true, cause);
        };
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory,
            Jackson2JsonMessageConverter converter,
            RetryOperationsInterceptor retryInterceptor) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(converter);
        factory.setAcknowledgeMode(AcknowledgeMode.MANUAL);
        factory.setPrefetchCount(PREFETCH_COUNT);
        factory.setAdviceChain(retryInterceptor);
        return factory;
    }
}
