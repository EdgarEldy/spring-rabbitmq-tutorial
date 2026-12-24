package com.edgareldy.springrabbitmqtutorial.inventoryservice.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.edgareldy.springrabbitmqtutorial.inventoryservice.entity.Stock;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@code @DataJpaTest} slice for {@link StockRepository} against a real
 * PostgreSQL instance started with Testcontainers, so Flyway's {@code V1}
 * migration applies for real and its {@code UNIQUE}/{@code CHECK} constraints
 * on {@code stock} are exercised the same way they would be in production,
 * not against an in-memory substitute.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers
class StockRepositoryTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void registerDatasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private StockRepository stockRepository;

    private Stock newStock(long productId, int quantity) {
        return Stock.builder()
                .productId(productId)
                .stockQuantity(quantity)
                .build();
    }

    @Test
    void _01_ShouldFindStock_WhenProductIdExists() {
        assertThat(stockRepository.findByProductId(1L))
                .isPresent()
                .get()
                .extracting(Stock::getStockQuantity)
                .isEqualTo(100);
    }

    @Test
    void _02_ShouldReturnEmpty_WhenProductIdUnknown() {
        assertThat(stockRepository.findByProductId(999L)).isEmpty();
    }

    @Test
    void _03_ShouldThrowDataIntegrityViolation_WhenProductIdDuplicated() {
        assertThatThrownBy(() -> stockRepository.saveAndFlush(newStock(1L, 10)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void _04_ShouldThrowDataIntegrityViolation_WhenStockQuantityNegative() {
        assertThatThrownBy(() -> stockRepository.saveAndFlush(newStock(42L, -1)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
