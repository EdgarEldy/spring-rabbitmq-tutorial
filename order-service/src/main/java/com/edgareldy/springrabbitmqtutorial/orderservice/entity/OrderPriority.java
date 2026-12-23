package com.edgareldy.springrabbitmqtutorial.orderservice.entity;

/**
 * Priority level of an {@link Order}, mapped by {@code OrderEventProducer}
 * to the AMQP message's {@code priority} property when publishing the
 * {@code OrderCreatedEvent}. Only changes delivery order under backlog on
 * {@code stock-decrement-queue}; it does not bypass prefetch or
 * acknowledgement, and has no effect once the queue is empty.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public enum OrderPriority {
    STANDARD,
    EXPRESS
}
