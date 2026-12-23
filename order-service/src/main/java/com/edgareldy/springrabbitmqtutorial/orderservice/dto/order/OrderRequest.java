package com.edgareldy.springrabbitmqtutorial.orderservice.dto.order;

import com.edgareldy.springrabbitmqtutorial.orderservice.entity.OrderPriority;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Payload accepted by {@code POST /api/v1/orders}. {@code priority} may be
 * omitted, in which case {@code OrderServiceImpl.create} defaults it to
 * {@link OrderPriority#STANDARD}.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public record OrderRequest(

        @NotNull(message = "Customer id must not be null")
        Long customerId,

        @NotNull(message = "Product id must not be null")
        Long productId,

        @NotNull(message = "Quantity must not be null")
        @Positive(message = "Quantity must be greater than zero")
        Integer quantity,

        OrderPriority priority
) {
}
