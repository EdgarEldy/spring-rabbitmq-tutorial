package com.edgareldy.springrabbitmqtutorial.integration.support;

/**
 * Cumulative {@code message_stats} counters RabbitMQ's management API reports for one queue:
 * {@code publishCount} is how many messages were ever published into the queue (by any
 * publisher, including dead-lettering), {@code ackCount} is how many were acknowledged by a
 * consumer. Both counters only accumulate, so they stay valid evidence that a message reached
 * a queue even after the application's own listener has already consumed and removed it, which
 * is exactly the race {@link RabbitManagementClient} is used to avoid in this test module.
 * <p>
 * Created edgar.muhamyangabo on 12/24/26
 * Author : edgar.muhamyangabo
 * Date : 12/24/26
 * Project : spring-rabbitmq-tutorial
 */
public record QueueMessageStats(long publishCount, long ackCount) {
}
