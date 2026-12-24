package com.edgareldy.springrabbitmqtutorial.orderservice.dto.order;

import com.edgareldy.springrabbitmqtutorial.orderservice.entity.OrderPriority;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.OrderStatus;
import java.math.BigDecimal;

/**
 * Representation of an {@code Order} returned by the API, never the JPA
 * entity itself.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public record OrderResponse(
        Long id,
        Long customerId,
        Long productId,
        int quantity,
        BigDecimal total,
        OrderStatus status,
        OrderPriority priority
) {
}
