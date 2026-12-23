package com.edgareldy.springrabbitmqtutorial.inventoryservice.service;

import com.edgareldy.springrabbitmqtutorial.inventoryservice.dto.stock.StockResponse;

/**
 * Business operations for {@code Stock}: the one read endpoint, and the
 * authoritative decrement triggered by {@code OrderEventConsumer}.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public interface StockService {

    StockResponse findByProductId(Long productId);

    void decrementStock(Long productId, int quantity);
}
