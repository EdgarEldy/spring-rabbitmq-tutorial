package com.edgareldy.springrabbitmqtutorial.orderservice.controller;

import com.edgareldy.springrabbitmqtutorial.common.dto.ApiResponse;
import com.edgareldy.springrabbitmqtutorial.common.dto.PageResponse;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.order.OrderRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.order.OrderResponse;
import com.edgareldy.springrabbitmqtutorial.orderservice.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing read and create endpoints for orders. {@code GET}
 * is public, {@code POST} requires a valid JWT (see {@code SecurityConfig}).
 * There is no update/delete: this tutorial's only order mutation is the
 * automatic {@code PENDING} to {@code CANCELLED} transition performed by
 * {@code OrderCancellationConsumer}.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<OrderResponse>>> findAll(Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(
                PageResponse.from(orderService.findAll(pageable)), "Orders retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<OrderResponse>> findById(@PathVariable Long id) {
        return ResponseEntity.ok(
                ApiResponse.success(orderService.findById(id), "Order retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<OrderResponse>> create(@Valid @RequestBody OrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(orderService.create(request), "Order created successfully"));
    }
}
