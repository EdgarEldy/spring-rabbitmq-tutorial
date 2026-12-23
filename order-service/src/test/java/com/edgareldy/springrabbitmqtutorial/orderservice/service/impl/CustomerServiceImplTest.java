package com.edgareldy.springrabbitmqtutorial.orderservice.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.edgareldy.springrabbitmqtutorial.common.exception.ResourceNotFoundException;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.customer.CustomerRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.customer.CustomerResponse;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.Customer;
import com.edgareldy.springrabbitmqtutorial.orderservice.mapper.CustomerMapper;
import com.edgareldy.springrabbitmqtutorial.orderservice.repository.CustomerRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/**
 * Unit tests for {@link CustomerServiceImpl}, with {@link CustomerRepository}
 * and {@link CustomerMapper} mocked.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@ExtendWith(MockitoExtension.class)
class CustomerServiceImplTest {

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private CustomerMapper customerMapper;

    @InjectMocks
    private CustomerServiceImpl customerService;

    private Customer customer;
    private CustomerResponse customerResponse;

    @BeforeEach
    void setUp() {
        customer = Customer.builder()
                .id(1L)
                .firstName("John")
                .lastName("Doe")
                .telephone("0123456789")
                .email("john.doe@example.com")
                .address("1 Main Street")
                .build();
        customerResponse = new CustomerResponse(
                1L, "John", "Doe", "0123456789", "john.doe@example.com", "1 Main Street");
    }

    @Test
    void _01_ShouldReturnMappedPage_WhenCustomersExist() {
        Pageable pageable = PageRequest.of(0, 10);
        when(customerRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(customer), pageable, 1));
        when(customerMapper.toResponse(customer)).thenReturn(customerResponse);

        Page<CustomerResponse> result = customerService.findAll(pageable);

        assertThat(result.getContent()).containsExactly(customerResponse);
        assertThat(result.getTotalElements()).isEqualTo(1);
    }

    @Test
    void _02_ShouldReturnResponse_WhenCustomerFound() {
        when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
        when(customerMapper.toResponse(customer)).thenReturn(customerResponse);

        assertThat(customerService.findById(1L)).isEqualTo(customerResponse);
    }

    @Test
    void _03_ShouldThrowNotFound_WhenCustomerMissing() {
        when(customerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> customerService.findById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void _04_ShouldSaveAndReturnResponse_WhenCreatingCustomer() {
        CustomerRequest request =
                new CustomerRequest("John", "Doe", "0123456789", "john.doe@example.com", "1 Main Street");
        when(customerMapper.toEntity(request)).thenReturn(customer);
        when(customerRepository.save(customer)).thenReturn(customer);
        when(customerMapper.toResponse(customer)).thenReturn(customerResponse);

        assertThat(customerService.create(request)).isEqualTo(customerResponse);
    }

    @Test
    void _05_ShouldApplyRequestAndReturnResponse_WhenUpdatingCustomer() {
        CustomerRequest request =
                new CustomerRequest("John", "Smith", "0123456789", "john.smith@example.com", "2 Second Street");
        CustomerResponse updatedResponse =
                new CustomerResponse(1L, "John", "Smith", "0123456789", "john.smith@example.com", "2 Second Street");
        when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
        when(customerRepository.save(customer)).thenReturn(customer);
        when(customerMapper.toResponse(customer)).thenReturn(updatedResponse);

        assertThat(customerService.update(1L, request)).isEqualTo(updatedResponse);

        verify(customerMapper).updateEntityFromRequest(request, customer);
    }

    @Test
    void _06_ShouldThrowNotFound_WhenCustomerMissingOnUpdate() {
        CustomerRequest request =
                new CustomerRequest("John", "Smith", "0123456789", "john.smith@example.com", "2 Second Street");
        when(customerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> customerService.update(99L, request))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(customerRepository, never()).save(any());
    }

    @Test
    void _07_ShouldRemoveCustomer_WhenCustomerFound() {
        when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));

        customerService.delete(1L);

        verify(customerRepository).delete(customer);
    }

    @Test
    void _08_ShouldThrowNotFound_WhenCustomerMissingOnDelete() {
        when(customerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> customerService.delete(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
