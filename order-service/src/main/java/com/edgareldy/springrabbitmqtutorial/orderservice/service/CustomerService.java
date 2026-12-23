package com.edgareldy.springrabbitmqtutorial.orderservice.service;

import com.edgareldy.springrabbitmqtutorial.orderservice.dto.customer.CustomerRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.customer.CustomerResponse;
import java.util.List;

/**
 * Business operations for {@code Customer}.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public interface CustomerService {

    List<CustomerResponse> findAll();

    CustomerResponse findById(Long id);

    CustomerResponse create(CustomerRequest request);

    CustomerResponse update(Long id, CustomerRequest request);

    void delete(Long id);
}
