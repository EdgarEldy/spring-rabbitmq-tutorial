package com.edgareldy.springrabbitmqtutorial.orderservice.entity;

/**
 * Lifecycle statuses for an {@link Order}. This tutorial has no "confirm"
 * step (no feedback channel from inventory-service), so every order stays
 * PENDING unless {@code OrderCancellationConsumer} auto-cancels it after the
 * TTL+DLX delay.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public enum OrderStatus {
    PENDING,
    CANCELLED
}
