package com.edgareldy.springrabbitmqtutorial.orderservice.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.edgareldy.springrabbitmqtutorial.common.exception.ResourceNotFoundException;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.product.ProductRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.product.ProductResponse;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.Category;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.Product;
import com.edgareldy.springrabbitmqtutorial.orderservice.mapper.ProductMapper;
import com.edgareldy.springrabbitmqtutorial.orderservice.repository.CategoryRepository;
import com.edgareldy.springrabbitmqtutorial.orderservice.repository.ProductRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/**
 * Unit tests for {@link ProductServiceImpl}, with {@link ProductRepository},
 * {@link CategoryRepository} and {@link ProductMapper} mocked.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@ExtendWith(MockitoExtension.class)
class ProductServiceImplTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private ProductMapper productMapper;

    @InjectMocks
    private ProductServiceImpl productService;

    private Category category;
    private Product product;
    private ProductResponse productResponse;

    @BeforeEach
    void setUp() {
        category = Category.builder().id(1L).categoryName("Electronics").build();
        product = Product.builder()
                .id(1L)
                .category(category)
                .productName("Laptop")
                .unitPrice(BigDecimal.valueOf(999.99))
                .stockQuantity(10)
                .build();
        productResponse = new ProductResponse(1L, 1L, "Electronics", "Laptop", BigDecimal.valueOf(999.99), 10);
    }

    @Test
    void _01_ShouldReturnMappedPage_WhenProductsExist() {
        Pageable pageable = PageRequest.of(0, 10);
        when(productRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(product), pageable, 1));
        when(productMapper.toResponse(product)).thenReturn(productResponse);

        Page<ProductResponse> result = productService.findAll(pageable);

        assertThat(result.getContent()).containsExactly(productResponse);
        assertThat(result.getTotalElements()).isEqualTo(1);
    }

    @Test
    void _02_ShouldReturnResponse_WhenProductFound() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(productMapper.toResponse(product)).thenReturn(productResponse);

        assertThat(productService.findById(1L)).isEqualTo(productResponse);
    }

    @Test
    void _03_ShouldThrowNotFound_WhenProductMissing() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.findById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void _04_ShouldResolveCategoryAndSave_WhenCreatingProduct() {
        ProductRequest request = new ProductRequest(1L, "Laptop", BigDecimal.valueOf(999.99), 10);
        when(productMapper.toEntity(request)).thenReturn(product);
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));
        when(productRepository.save(product)).thenReturn(product);
        when(productMapper.toResponse(product)).thenReturn(productResponse);

        assertThat(productService.create(request)).isEqualTo(productResponse);

        assertThat(product.getCategory()).isEqualTo(category);
    }

    @Test
    void _05_ShouldThrowNotFound_WhenCategoryMissingOnCreate() {
        ProductRequest request = new ProductRequest(99L, "Laptop", BigDecimal.valueOf(999.99), 10);
        when(productMapper.toEntity(request)).thenReturn(product);
        when(categoryRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.create(request))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(productRepository, never()).save(any());
    }

    @Test
    void _06_ShouldApplyRequestAndReturnResponse_WhenUpdatingProduct() {
        ProductRequest request = new ProductRequest(1L, "Laptop Pro", BigDecimal.valueOf(1099.99), 5);
        ProductResponse updatedResponse =
                new ProductResponse(1L, 1L, "Electronics", "Laptop Pro", BigDecimal.valueOf(1099.99), 5);
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));
        when(productRepository.save(product)).thenReturn(product);
        when(productMapper.toResponse(product)).thenReturn(updatedResponse);

        assertThat(productService.update(1L, request)).isEqualTo(updatedResponse);

        verify(productMapper).updateEntityFromRequest(request, product);
    }

    @Test
    void _07_ShouldThrowNotFound_WhenProductMissingOnUpdate() {
        ProductRequest request = new ProductRequest(1L, "Laptop Pro", BigDecimal.valueOf(1099.99), 5);
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.update(99L, request))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(productRepository, never()).save(any());
    }

    @Test
    void _08_ShouldRemoveProduct_WhenProductFound() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));

        productService.delete(1L);

        verify(productRepository).delete(product);
    }

    @Test
    void _09_ShouldThrowNotFound_WhenProductMissingOnDelete() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.delete(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
