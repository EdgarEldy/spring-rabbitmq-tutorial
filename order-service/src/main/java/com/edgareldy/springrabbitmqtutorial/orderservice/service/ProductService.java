package com.edgareldy.springrabbitmqtutorial.orderservice.service;

import com.edgareldy.springrabbitmqtutorial.orderservice.dto.product.ProductRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.product.ProductResponse;
import java.util.List;

/**
 * Business operations for {@code Product}.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public interface ProductService {

    List<ProductResponse> findAll();

    ProductResponse findById(Long id);

    ProductResponse create(ProductRequest request);

    ProductResponse update(Long id, ProductRequest request);

    void delete(Long id);
}
