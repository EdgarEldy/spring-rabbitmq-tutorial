package com.edgareldy.springrabbitmqtutorial.orderservice.dto.category;

/**
 * Representation of a {@code Category} returned by the API, never the JPA
 * entity itself.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public record CategoryResponse(
        Long id,
        String categoryName
) {
}
