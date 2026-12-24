package com.edgareldy.springrabbitmqtutorial.orderservice.mapper;

import com.edgareldy.springrabbitmqtutorial.orderservice.dto.order.OrderResponse;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.Order;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * MapStruct mapper converting {@link Order} to {@link OrderResponse}. No
 * request-to-entity mapping: {@code OrderServiceImpl.create} builds the
 * entity itself, since it needs the looked-up {@code Customer}/{@code Product}
 * and the computed {@code total}, not a direct field copy.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@Mapper(componentModel = "spring")
public interface OrderMapper {

    @Mapping(target = "customerId", source = "customer.id")
    @Mapping(target = "productId", source = "product.id")
    OrderResponse toResponse(Order order);
}
