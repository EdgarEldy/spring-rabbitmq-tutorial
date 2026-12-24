package com.edgareldy.springrabbitmqtutorial.integration.support;

/**
 * Cumulative {@code message_stats} counters RabbitMQ's management API reports for one queue.
 * All three counters only accumulate, so they stay valid evidence a message reached a queue
 * even after the application's own listener has already consumed and removed it, which is
 * exactly the race {@link RabbitManagementClient} is used to avoid in this test module.
 * <p>
 * {@code publishCount} only counts messages that arrived through an actual AMQP
 * {@code basic.publish} from a client (verified empirically against RabbitMQ 3.13): a message
 * that arrives in a queue purely by dead-lettering does <strong>not</strong> increment it.
 * {@code deliverGetCount} (incremented when a consumer is handed the message) and
 * {@code ackCount} (incremented once it acknowledges it) both increase in either case, so the
 * dead-letter scenario in {@code OrderInventoryIntegrationTest} asserts on
 * {@code deliverGetCount} instead of {@code publishCount}.
 * <p>
 * Created edgar.muhamyangabo on 12/24/26
 * Author : edgar.muhamyangabo
 * Date : 12/24/26
 * Project : spring-rabbitmq-tutorial
 */
public record QueueMessageStats(long publishCount, long deliverGetCount, long ackCount) {
}
