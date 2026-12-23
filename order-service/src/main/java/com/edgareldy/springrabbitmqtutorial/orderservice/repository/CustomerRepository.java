package com.edgareldy.springrabbitmqtutorial.orderservice.repository;

import com.edgareldy.springrabbitmqtutorial.orderservice.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link Customer}.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public interface CustomerRepository extends JpaRepository<Customer, Long> {
}
