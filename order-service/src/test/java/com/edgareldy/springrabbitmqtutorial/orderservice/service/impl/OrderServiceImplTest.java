package com.edgareldy.springrabbitmqtutorial.orderservice.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.edgareldy.springrabbitmqtutorial.common.exception.BusinessRuleException;
import com.edgareldy.springrabbitmqtutorial.common.exception.ResourceNotFoundException;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.order.OrderRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.Customer;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.Order;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.OrderPriority;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.Product;
import com.edgareldy.springrabbitmqtutorial.orderservice.mapper.OrderMapper;
import com.edgareldy.springrabbitmqtutorial.orderservice.messaging.producer.OrderEventProducer;
import com.edgareldy.springrabbitmqtutorial.orderservice.repository.CustomerRepository;
import com.edgareldy.springrabbitmqtutorial.orderservice.repository.OrderRepository;
import com.edgareldy.springrabbitmqtutorial.orderservice.repository.ProductRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Unit tests for {@link OrderServiceImpl}, with every repository, the
 * {@link OrderMapper} and the {@link OrderEventProducer} mocked. The
 * after-commit publish is exercised by driving
 * {@link TransactionSynchronizationManager} manually, since no real
 * transaction manager runs in this test.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private OrderMapper orderMapper;

    @Mock
    private OrderEventProducer orderEventProducer;

    @InjectMocks
    private OrderServiceImpl orderService;

    private Customer customer;
    private Product product;

    @BeforeEach
    void setUp() {
        customer = Customer.builder().id(1L).firstName("John").lastName("Doe").build();
        product = Product.builder()
                .id(1L)
                .productName("Laptop")
                .unitPrice(BigDecimal.valueOf(100))
                .stockQuantity(5)
                .build();

        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void _01_ShouldThrowBusinessRuleException_WhenStockInsufficient() {
        OrderRequest request = new OrderRequest(1L, 1L, 10, null);
        when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));

        assertThatThrownBy(() -> orderService.create(request))
                .isInstanceOf(BusinessRuleException.class);

        verify(orderRepository, never()).save(any());
    }

    @Test
    void _02_ShouldComputeTotalAsUnitPriceTimesQuantity_WhenCreatingOrder() {
        OrderRequest request = new OrderRequest(1L, 1L, 3, OrderPriority.STANDARD);
        when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        orderService.create(request);

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(orderCaptor.capture());
        assertThat(orderCaptor.getValue().getTotal()).isEqualByComparingTo(BigDecimal.valueOf(300));
    }

    @Test
    void _03_ShouldDefaultPriorityToStandard_WhenPriorityNull() {
        OrderRequest request = new OrderRequest(1L, 1L, 1, null);
        when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        orderService.create(request);

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(orderCaptor.capture());
        assertThat(orderCaptor.getValue().getPriority()).isEqualTo(OrderPriority.STANDARD);
    }

    @Test
    void _04_ShouldKeepRequestedPriority_WhenPriorityExpress() {
        OrderRequest request = new OrderRequest(1L, 1L, 1, OrderPriority.EXPRESS);
        when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        orderService.create(request);

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(orderCaptor.capture());
        assertThat(orderCaptor.getValue().getPriority()).isEqualTo(OrderPriority.EXPRESS);
    }

    @Test
    void _05_ShouldNotPublishBeforeCommit_ThenPublishOnlyAfterCommit_WhenOrderCreated() {
        OrderRequest request = new OrderRequest(1L, 1L, 1, null);
        Order saved = Order.builder().id(42L).customer(customer).product(product).quantity(1).build();
        when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(orderRepository.save(any(Order.class))).thenReturn(saved);

        orderService.create(request);

        verify(orderEventProducer, never()).publishOrderCreatedEvents(any());

        TransactionSynchronizationManager.getSynchronizations().forEach(
                synchronization -> synchronization.afterCommit());

        verify(orderEventProducer).publishOrderCreatedEvents(saved);
    }

    @Test
    void _06_ShouldThrowNotFound_WhenCustomerMissing() {
        OrderRequest request = new OrderRequest(99L, 1L, 1, null);
        when(customerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.create(request))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(orderRepository, never()).save(any());
    }

    @Test
    void _07_ShouldThrowNotFound_WhenProductMissing() {
        OrderRequest request = new OrderRequest(1L, 99L, 1, null);
        when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.create(request))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(orderRepository, never()).save(any());
    }

    @Test
    void _08_ShouldThrowNotFound_WhenOrderMissing() {
        when(orderRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.findById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
