package com.edgareldy.springrabbitmqtutorial.orderservice.repository;

import com.edgareldy.springrabbitmqtutorial.orderservice.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link Category}.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public interface CategoryRepository extends JpaRepository<Category, Long> {
}
