package com.edgareldy.springrabbitmqtutorial.orderservice.dto.product;

import java.math.BigDecimal;

/**
 * Representation of a {@code Product} returned by the API, never the JPA
 * entity itself.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public record ProductResponse(
        Long id,
        Long categoryId,
        String categoryName,
        String productName,
        BigDecimal unitPrice,
        int stockQuantity
) {
}
