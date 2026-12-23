package com.edgareldy.springrabbitmqtutorial.inventoryservice.controller;

import com.edgareldy.springrabbitmqtutorial.common.dto.ApiResponse;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.dto.stock.StockResponse;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.service.StockService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing the one read endpoint inventory-service owns:
 * the current authoritative stock level for a product. Requires the same
 * bearer JWT order-service issues (see {@code SecurityConfig}). Delegates
 * entirely to {@link StockService}; no business logic lives here.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@RestController
@RequestMapping("/api/v1/stock")
@RequiredArgsConstructor
public class StockController {

    private final StockService stockService;

    @GetMapping("/{productId}")
    public ResponseEntity<ApiResponse<StockResponse>> findByProductId(@PathVariable Long productId) {
        return ResponseEntity.ok(
                ApiResponse.success(stockService.findByProductId(productId), "Stock retrieved successfully"));
    }
}
