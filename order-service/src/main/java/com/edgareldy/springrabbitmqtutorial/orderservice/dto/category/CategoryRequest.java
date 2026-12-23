package com.edgareldy.springrabbitmqtutorial.orderservice.dto.category;

import jakarta.validation.constraints.NotBlank;

/**
 * Payload accepted by {@code POST}/{@code PUT} {@code /api/v1/categories}.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public record CategoryRequest(

        @NotBlank(message = "Category name must not be blank")
        String categoryName
) {
}
