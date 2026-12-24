package com.edgareldy.springrabbitmqtutorial.orderservice.dto.auth;

/**
 * Payload returned by {@code POST /api/v1/auth/login}: the bearer JWT both
 * order-service's own write endpoints and inventory-service's read endpoint
 * accept.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public record AuthResponse(
        String token
) {

    // Overrides the compiler-generated toString(): never log a live bearer credential.
    @Override
    public String toString() {
        return "AuthResponse[token=***]";
    }
}
