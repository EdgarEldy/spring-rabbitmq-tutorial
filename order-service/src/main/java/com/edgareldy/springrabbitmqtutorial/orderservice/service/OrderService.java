package com.edgareldy.springrabbitmqtutorial.orderservice.service;

import com.edgareldy.springrabbitmqtutorial.orderservice.dto.order.OrderRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.order.OrderResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Business operations for {@code Order}.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public interface OrderService {

    Page<OrderResponse> findAll(Pageable pageable);

    OrderResponse findById(Long id);

    OrderResponse create(OrderRequest request);
}
