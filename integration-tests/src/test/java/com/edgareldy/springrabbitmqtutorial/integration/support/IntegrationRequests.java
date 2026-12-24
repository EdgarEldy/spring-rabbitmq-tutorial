package com.edgareldy.springrabbitmqtutorial.integration.support;

import java.math.BigDecimal;

/**
 * Minimal request payload records mirroring the JSON shapes order-service's own
 * {@code CategoryRequest}/{@code ProductRequest}/{@code CustomerRequest}/{@code OrderRequest}/
 * {@code RegisterRequest}/{@code LoginRequest} accept. Not a dependency on order-service's main
 * code (this module never imports either service's package, only {@code common-lib}), just the
 * same field names so Jackson serializes a body the real controllers deserialize correctly:
 * exactly what a true black box caller (a browser, curl, another team's client) would send,
 * with no shared compile-time contract beyond the JSON wire format itself.
 * <p>
 * Created edgar.muhamyangabo on 12/24/26
 * Author : edgar.muhamyangabo
 * Date : 12/24/26
 * Project : spring-rabbitmq-tutorial
 */
public final class IntegrationRequests {

    private IntegrationRequests() {
    }

    public record RegisterRequest(String username, String email, String password) {
    }

    public record LoginRequest(String username, String password) {
    }

    public record CategoryRequest(String categoryName) {
    }

    public record ProductRequest(Long categoryId, String productName, BigDecimal unitPrice, Integer stockQuantity) {
    }

    public record CustomerRequest(String firstName, String lastName, String telephone, String email, String address) {
    }

    public record OrderRequest(Long customerId, Long productId, Integer quantity, String priority) {
    }
}
