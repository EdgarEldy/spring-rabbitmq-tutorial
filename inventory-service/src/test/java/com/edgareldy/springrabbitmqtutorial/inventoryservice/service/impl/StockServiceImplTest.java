package com.edgareldy.springrabbitmqtutorial.inventoryservice.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.edgareldy.springrabbitmqtutorial.common.exception.BusinessRuleException;
import com.edgareldy.springrabbitmqtutorial.common.exception.ResourceNotFoundException;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.dto.stock.StockResponse;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.entity.Stock;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.mapper.StockMapper;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.repository.StockRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for {@link StockServiceImpl}, with {@link StockRepository} and
 * {@link StockMapper} mocked.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@ExtendWith(MockitoExtension.class)
class StockServiceImplTest {

    @Mock
    private StockRepository stockRepository;

    @Mock
    private StockMapper stockMapper;

    @InjectMocks
    private StockServiceImpl stockService;

    private Stock stock;

    @BeforeEach
    void setUp() {
        stock = Stock.builder().id(1L).productId(1L).stockQuantity(10).build();
    }

    @Test
    void _01_ShouldReturnMappedResponse_WhenStockFound() {
        StockResponse response = new StockResponse(1L, 10);
        when(stockRepository.findByProductId(1L)).thenReturn(Optional.of(stock));
        when(stockMapper.toResponse(stock)).thenReturn(response);

        assertThat(stockService.findByProductId(1L)).isEqualTo(response);
    }

    @Test
    void _02_ShouldThrowNotFound_WhenStockMissing() {
        when(stockRepository.findByProductId(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> stockService.findByProductId(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void _03_ShouldDecrementQuantity_WhenEnoughStockAvailable() {
        when(stockRepository.findByProductId(1L)).thenReturn(Optional.of(stock));
        when(stockRepository.save(stock)).thenReturn(stock);

        stockService.decrementStock(1L, 4);

        assertThat(stock.getStockQuantity()).isEqualTo(6);
        verify(stockRepository).save(stock);
    }

    @Test
    void _04_ShouldThrowBusinessRule_WhenDecrementWouldGoNegative() {
        when(stockRepository.findByProductId(1L)).thenReturn(Optional.of(stock));

        assertThatThrownBy(() -> stockService.decrementStock(1L, 11))
                .isInstanceOf(BusinessRuleException.class);

        verify(stockRepository, never()).save(any());
    }

    @Test
    void _05_ShouldThrowNotFound_WhenDecrementingUnknownProduct() {
        when(stockRepository.findByProductId(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> stockService.decrementStock(99L, 1))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void _06_ShouldAllowDecrementingToExactlyZero() {
        when(stockRepository.findByProductId(1L)).thenReturn(Optional.of(stock));
        when(stockRepository.save(stock)).thenReturn(stock);

        stockService.decrementStock(1L, 10);

        assertThat(stock.getStockQuantity()).isZero();
    }
}
