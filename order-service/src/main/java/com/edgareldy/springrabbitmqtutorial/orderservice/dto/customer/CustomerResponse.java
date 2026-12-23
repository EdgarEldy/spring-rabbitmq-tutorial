package com.edgareldy.springrabbitmqtutorial.orderservice.dto.customer;

/**
 * Representation of a {@code Customer} returned by the API, never the JPA
 * entity itself.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public record CustomerResponse(
        Long id,
        String firstName,
        String lastName,
        String telephone,
        String email,
        String address
) {
}
