package com.edgareldy.springrabbitmqtutorial.inventoryservice.service.impl;

import com.edgareldy.springrabbitmqtutorial.common.exception.BusinessRuleException;
import com.edgareldy.springrabbitmqtutorial.common.exception.ResourceNotFoundException;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.dto.stock.StockResponse;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.entity.Stock;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.mapper.StockMapper;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.repository.StockRepository;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.service.StockService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Default {@link StockService} implementation. {@code decrementStock} is the
 * only place this tutorial ever writes the authoritative stock count, called
 * from {@code OrderEventConsumer} on every {@code OrderCreatedEvent}. It
 * throws {@link BusinessRuleException} rather than clamping to zero if the
 * decrement would go negative, so the caller can leave the message unacked
 * and let it dead-letter instead of silently under-reporting stock. This
 * method does not implement idempotency: at-least-once delivery means it can
 * run more than once for the same order, a known, deliberate limitation of
 * this tutorial rather than an oversight.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@Service
@RequiredArgsConstructor
@Transactional
public class StockServiceImpl implements StockService {

    private final StockRepository stockRepository;
    private final StockMapper stockMapper;

    @Override
    @Transactional(readOnly = true)
    public StockResponse findByProductId(Long productId) {
        return stockMapper.toResponse(getOrThrow(productId));
    }

    @Override
    public void decrementStock(Long productId, int quantity) {
        Stock stock = getOrThrow(productId);
        int remaining = stock.getStockQuantity() - quantity;
        if (remaining < 0) {
            throw new BusinessRuleException(
                    "Decrementing stock for product " + productId + " by " + quantity
                            + " would go below zero (current: " + stock.getStockQuantity() + ")");
        }
        stock.setStockQuantity(remaining);
        stockRepository.save(stock);
    }

    private Stock getOrThrow(Long productId) {
        return stockRepository.findByProductId(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Stock not found for product id " + productId));
    }
}
