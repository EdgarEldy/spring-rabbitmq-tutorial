package com.edgareldy.springrabbitmqtutorial.orderservice.service.impl;

import com.edgareldy.springrabbitmqtutorial.common.exception.BusinessRuleException;
import com.edgareldy.springrabbitmqtutorial.common.exception.ResourceNotFoundException;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.order.OrderRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.order.OrderResponse;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.Customer;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.Order;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.OrderPriority;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.Product;
import com.edgareldy.springrabbitmqtutorial.orderservice.mapper.OrderMapper;
import com.edgareldy.springrabbitmqtutorial.orderservice.messaging.producer.OrderEventProducer;
import com.edgareldy.springrabbitmqtutorial.orderservice.repository.CustomerRepository;
import com.edgareldy.springrabbitmqtutorial.orderservice.repository.OrderRepository;
import com.edgareldy.springrabbitmqtutorial.orderservice.repository.ProductRepository;
import com.edgareldy.springrabbitmqtutorial.orderservice.service.OrderService;
import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Default {@link OrderService} implementation. {@code create} checks the
 * product's cached {@code stockQuantity} only (never calling
 * inventory-service), then publishes every RabbitMQ message for the new
 * order from a {@link TransactionSynchronizationManager} after-commit
 * callback, never before the transaction that persisted it has committed.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@Service
@RequiredArgsConstructor
@Transactional
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;
    private final OrderMapper orderMapper;
    private final OrderEventProducer orderEventProducer;

    @Override
    @Transactional(readOnly = true)
    public Page<OrderResponse> findAll(Pageable pageable) {
        return orderRepository.findAll(pageable).map(orderMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse findById(Long id) {
        return orderMapper.toResponse(getOrThrow(id));
    }

    @Override
    public OrderResponse create(OrderRequest request) {
        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id " + request.customerId()));
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id " + request.productId()));

        if (product.getStockQuantity() < request.quantity()) {
            throw new BusinessRuleException(
                    "Insufficient stock for product " + product.getId() + ": requested " + request.quantity()
                            + ", available " + product.getStockQuantity());
        }

        BigDecimal total = product.getUnitPrice().multiply(BigDecimal.valueOf(request.quantity()));
        Order order = Order.builder()
                .customer(customer)
                .product(product)
                .quantity(request.quantity())
                .total(total)
                .priority(request.priority() != null ? request.priority() : OrderPriority.STANDARD)
                .build();

        Order saved = orderRepository.save(order);
        publishAfterCommit(saved);
        return orderMapper.toResponse(saved);
    }

    private void publishAfterCommit(Order order) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                orderEventProducer.publishOrderCreatedEvents(order);
            }
        });
    }

    private Order getOrThrow(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id " + id));
    }
}
