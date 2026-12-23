package com.edgareldy.springrabbitmqtutorial.orderservice.dto.auth;

import jakarta.validation.constraints.NotBlank;

/**
 * Payload accepted by {@code POST /api/v1/auth/login}.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public record LoginRequest(

        @NotBlank(message = "Username must not be blank")
        String username,

        @NotBlank(message = "Password must not be blank")
        String password
) {

    // Overrides the compiler-generated toString(): never log a raw password.
    @Override
    public String toString() {
        return "LoginRequest[username=%s, password=***]".formatted(username);
    }
}
