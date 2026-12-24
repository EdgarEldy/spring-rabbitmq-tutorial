package com.edgareldy.springrabbitmqtutorial.inventoryservice.dto.stock;

/**
 * Representation of a {@code Stock} returned by the API, never the JPA
 * entity itself.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public record StockResponse(
        Long productId,
        int stockQuantity
) {
}
