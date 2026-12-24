package com.edgareldy.springrabbitmqtutorial.orderservice.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.edgareldy.springrabbitmqtutorial.common.exception.ResourceNotFoundException;
import com.edgareldy.springrabbitmqtutorial.common.security.JwtService;
import com.edgareldy.springrabbitmqtutorial.common.security.RestAccessDeniedHandler;
import com.edgareldy.springrabbitmqtutorial.common.security.RestAuthenticationEntryPoint;
import com.edgareldy.springrabbitmqtutorial.orderservice.config.SecurityConfig;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.category.CategoryRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.category.CategoryResponse;
import com.edgareldy.springrabbitmqtutorial.orderservice.service.CategoryService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;

/**
 * {@code @WebMvcTest} slice for {@link CategoryController}, run with the
 * real {@link SecurityConfig} filter chain: {@code GET} is public,
 * {@code POST}/{@code PUT}/{@code DELETE} require a valid JWT, simulated here
 * by mocking {@link JwtService} and {@link UserDetailsService} rather than
 * issuing a real token.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@ExtendWith(SpringExtension.class)
@WebMvcTest(CategoryController.class)
@Import({SecurityConfig.class, RestAuthenticationEntryPoint.class, RestAccessDeniedHandler.class})
class CategoryControllerTest {

    private static final String VALID_TOKEN = "valid-token";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private CategoryService categoryService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private void mockValidToken() {
        UserDetails userDetails = User.withUsername("jdoe").password("ignored").authorities(List.of()).build();
        when(jwtService.validateToken(VALID_TOKEN)).thenReturn(true);
        when(jwtService.extractUsername(VALID_TOKEN)).thenReturn("jdoe");
        when(userDetailsService.loadUserByUsername("jdoe")).thenReturn(userDetails);
    }

    @Test
    void _01_ShouldReturnOk_WhenListingCategoriesWithoutAuth() throws Exception {
        CategoryResponse response = new CategoryResponse(1L, "Electronics");
        when(categoryService.findAll(any())).thenReturn(new PageImpl<>(List.of(response), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/v1/categories").with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].categoryName").value("Electronics"));
    }

    @Test
    void _02_ShouldReturnOk_WhenFindingCategoryByIdWithoutAuth() throws Exception {
        when(categoryService.findById(1L)).thenReturn(new CategoryResponse(1L, "Electronics"));

        mockMvc.perform(get("/api/v1/categories/{id}", 1L).with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.categoryName").value("Electronics"));
    }

    @Test
    void _03_ShouldReturnNotFound_WhenFindingMissingCategory() throws Exception {
        when(categoryService.findById(99L)).thenThrow(new ResourceNotFoundException("Category not found with id 99"));

        mockMvc.perform(get("/api/v1/categories/{id}", 99L).with(anonymous()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void _04_ShouldReturnUnauthorized_WhenCreatingCategoryWithoutAuth() throws Exception {
        CategoryRequest request = new CategoryRequest("Electronics");

        mockMvc.perform(post("/api/v1/categories")
                        .with(anonymous())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data.title").value("Unauthorized"));
    }

    @Test
    void _05_ShouldReturnCreated_WhenCreatingCategoryWithValidToken() throws Exception {
        mockValidToken();
        CategoryRequest request = new CategoryRequest("Electronics");
        when(categoryService.create(eq(request))).thenReturn(new CategoryResponse(1L, "Electronics"));

        mockMvc.perform(post("/api/v1/categories")
                        .header("Authorization", "Bearer " + VALID_TOKEN)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.categoryName").value("Electronics"));
    }

    @Test
    void _06_ShouldReturnBadRequest_WhenCreatingCategoryWithBlankName() throws Exception {
        mockValidToken();
        CategoryRequest request = new CategoryRequest(" ");

        mockMvc.perform(post("/api/v1/categories")
                        .header("Authorization", "Bearer " + VALID_TOKEN)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void _07_ShouldReturnOk_WhenUpdatingCategoryWithValidToken() throws Exception {
        mockValidToken();
        CategoryRequest request = new CategoryRequest("Home Appliances");
        when(categoryService.update(eq(1L), eq(request))).thenReturn(new CategoryResponse(1L, "Home Appliances"));

        mockMvc.perform(put("/api/v1/categories/{id}", 1L)
                        .header("Authorization", "Bearer " + VALID_TOKEN)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.categoryName").value("Home Appliances"));
    }

    @Test
    void _08_ShouldReturnUnauthorized_WhenDeletingCategoryWithoutAuth() throws Exception {
        mockMvc.perform(delete("/api/v1/categories/{id}", 1L).with(anonymous()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void _09_ShouldReturnOk_WhenDeletingCategoryWithValidToken() throws Exception {
        mockValidToken();

        mockMvc.perform(delete("/api/v1/categories/{id}", 1L)
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }
}
