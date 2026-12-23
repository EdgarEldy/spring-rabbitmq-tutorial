package com.edgareldy.springrabbitmqtutorial.common.event;

/**
 * Message payload published by order-service to {@code order-events-exchange}
 * and consumed by inventory-service's stock-decrement listener. The only
 * class both services' main code depends on in common besides
 * {@code ApiResponse}/the shared exceptions/{@code JwtService}; a breaking
 * change here fails the whole reactor build immediately.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public record OrderCreatedEvent(
        Long orderId,
        Long productId,
        int quantity,
        String priority
) {
}
