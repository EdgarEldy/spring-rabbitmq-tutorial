package com.edgareldy.springrabbitmqtutorial.orderservice.service.impl;

import com.edgareldy.springrabbitmqtutorial.common.exception.ResourceNotFoundException;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.customer.CustomerRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.customer.CustomerResponse;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.Customer;
import com.edgareldy.springrabbitmqtutorial.orderservice.mapper.CustomerMapper;
import com.edgareldy.springrabbitmqtutorial.orderservice.repository.CustomerRepository;
import com.edgareldy.springrabbitmqtutorial.orderservice.service.CustomerService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Default {@link CustomerService} implementation.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@Service
@RequiredArgsConstructor
@Transactional
public class CustomerServiceImpl implements CustomerService {

    private final CustomerRepository customerRepository;
    private final CustomerMapper customerMapper;

    @Override
    @Transactional(readOnly = true)
    public Page<CustomerResponse> findAll(Pageable pageable) {
        return customerRepository.findAll(pageable).map(customerMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerResponse findById(Long id) {
        return customerMapper.toResponse(getOrThrow(id));
    }

    @Override
    public CustomerResponse create(CustomerRequest request) {
        Customer customer = customerMapper.toEntity(request);
        return customerMapper.toResponse(customerRepository.save(customer));
    }

    @Override
    public CustomerResponse update(Long id, CustomerRequest request) {
        Customer customer = getOrThrow(id);
        customerMapper.updateEntityFromRequest(request, customer);
        return customerMapper.toResponse(customerRepository.save(customer));
    }

    @Override
    public void delete(Long id) {
        customerRepository.delete(getOrThrow(id));
    }

    private Customer getOrThrow(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id " + id));
    }
}
