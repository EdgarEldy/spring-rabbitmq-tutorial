package com.edgareldy.springrabbitmqtutorial.orderservice.dto.product;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

/**
 * Payload accepted by {@code POST}/{@code PUT} {@code /api/v1/products}.
 * {@code stockQuantity} here seeds or corrects the cached count; it is never
 * touched again outside this endpoint, since inventory-service never calls
 * back into order-service.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public record ProductRequest(

        @NotNull(message = "Category id must not be null")
        Long categoryId,

        @NotBlank(message = "Product name must not be blank")
        String productName,

        @NotNull(message = "Unit price must not be null")
        @Positive(message = "Unit price must be greater than zero")
        BigDecimal unitPrice,

        @NotNull(message = "Stock quantity must not be null")
        @Min(value = 0, message = "Stock quantity must not be negative")
        Integer stockQuantity
) {
}
