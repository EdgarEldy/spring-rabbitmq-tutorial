package com.edgareldy.springrabbitmqtutorial.orderservice.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.edgareldy.springrabbitmqtutorial.common.exception.ResourceNotFoundException;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.category.CategoryRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.category.CategoryResponse;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.Category;
import com.edgareldy.springrabbitmqtutorial.orderservice.mapper.CategoryMapper;
import com.edgareldy.springrabbitmqtutorial.orderservice.repository.CategoryRepository;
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
 * Unit tests for {@link CategoryServiceImpl}, with {@link CategoryRepository}
 * and {@link CategoryMapper} mocked.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@ExtendWith(MockitoExtension.class)
class CategoryServiceImplTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private CategoryMapper categoryMapper;

    @InjectMocks
    private CategoryServiceImpl categoryService;

    private Category category;
    private CategoryResponse categoryResponse;

    @BeforeEach
    void setUp() {
        category = Category.builder().id(1L).categoryName("Electronics").build();
        categoryResponse = new CategoryResponse(1L, "Electronics");
    }

    @Test
    void _01_ShouldReturnMappedPage_WhenCategoriesExist() {
        Pageable pageable = PageRequest.of(0, 10);
        when(categoryRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(category), pageable, 1));
        when(categoryMapper.toResponse(category)).thenReturn(categoryResponse);

        Page<CategoryResponse> result = categoryService.findAll(pageable);

        assertThat(result.getContent()).containsExactly(categoryResponse);
        assertThat(result.getTotalElements()).isEqualTo(1);
    }

    @Test
    void _02_ShouldReturnResponse_WhenCategoryFound() {
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));
        when(categoryMapper.toResponse(category)).thenReturn(categoryResponse);

        assertThat(categoryService.findById(1L)).isEqualTo(categoryResponse);
    }

    @Test
    void _03_ShouldThrowNotFound_WhenCategoryMissing() {
        when(categoryRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.findById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void _04_ShouldSaveAndReturnResponse_WhenCreatingCategory() {
        CategoryRequest request = new CategoryRequest("Electronics");
        when(categoryMapper.toEntity(request)).thenReturn(category);
        when(categoryRepository.save(category)).thenReturn(category);
        when(categoryMapper.toResponse(category)).thenReturn(categoryResponse);

        assertThat(categoryService.create(request)).isEqualTo(categoryResponse);
    }

    @Test
    void _05_ShouldApplyRequestAndReturnResponse_WhenUpdatingCategory() {
        CategoryRequest request = new CategoryRequest("Home Appliances");
        CategoryResponse updatedResponse = new CategoryResponse(1L, "Home Appliances");
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));
        when(categoryRepository.save(category)).thenReturn(category);
        when(categoryMapper.toResponse(category)).thenReturn(updatedResponse);

        assertThat(categoryService.update(1L, request)).isEqualTo(updatedResponse);

        verify(categoryMapper).updateEntityFromRequest(request, category);
    }

    @Test
    void _06_ShouldThrowNotFound_WhenCategoryMissingOnUpdate() {
        CategoryRequest request = new CategoryRequest("Home Appliances");
        when(categoryRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.update(99L, request))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(categoryRepository, never()).save(any());
    }

    @Test
    void _07_ShouldRemoveCategory_WhenCategoryFound() {
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));

        categoryService.delete(1L);

        verify(categoryRepository).delete(category);
    }

    @Test
    void _08_ShouldThrowNotFound_WhenCategoryMissingOnDelete() {
        when(categoryRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.delete(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
