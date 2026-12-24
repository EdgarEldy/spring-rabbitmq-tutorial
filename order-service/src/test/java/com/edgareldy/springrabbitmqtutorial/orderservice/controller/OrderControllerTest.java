package com.edgareldy.springrabbitmqtutorial.orderservice.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.edgareldy.springrabbitmqtutorial.common.exception.BusinessRuleException;
import com.edgareldy.springrabbitmqtutorial.common.exception.ResourceNotFoundException;
import com.edgareldy.springrabbitmqtutorial.common.security.JwtService;
import com.edgareldy.springrabbitmqtutorial.common.security.RestAccessDeniedHandler;
import com.edgareldy.springrabbitmqtutorial.common.security.RestAuthenticationEntryPoint;
import com.edgareldy.springrabbitmqtutorial.orderservice.config.SecurityConfig;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.order.OrderRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.order.OrderResponse;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.OrderPriority;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.OrderStatus;
import com.edgareldy.springrabbitmqtutorial.orderservice.service.OrderService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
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
 * {@code @WebMvcTest} slice for {@link OrderController}, run with the real
 * {@link SecurityConfig} filter chain: {@code GET} is public, {@code POST}
 * requires a valid JWT, simulated here by mocking {@link JwtService} and
 * {@link UserDetailsService} rather than issuing a real token.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@ExtendWith(SpringExtension.class)
@WebMvcTest(OrderController.class)
@Import({SecurityConfig.class, RestAuthenticationEntryPoint.class, RestAccessDeniedHandler.class})
class OrderControllerTest {

    private static final String VALID_TOKEN = "valid-token";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private OrderService orderService;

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
    void _01_ShouldReturnOk_WhenListingOrdersWithoutAuth() throws Exception {
        OrderResponse response = new OrderResponse(
                1L, 1L, 1L, 2, BigDecimal.valueOf(200), OrderStatus.PENDING, OrderPriority.STANDARD);
        when(orderService.findAll(any())).thenReturn(new PageImpl<>(List.of(response), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/v1/orders").with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].quantity").value(2));
    }

    @Test
    void _02_ShouldReturnOk_WhenFindingOrderByIdWithoutAuth() throws Exception {
        when(orderService.findById(1L)).thenReturn(new OrderResponse(
                1L, 1L, 1L, 2, BigDecimal.valueOf(200), OrderStatus.PENDING, OrderPriority.STANDARD));

        mockMvc.perform(get("/api/v1/orders/{id}", 1L).with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"));
    }

    @Test
    void _03_ShouldReturnNotFound_WhenFindingMissingOrder() throws Exception {
        when(orderService.findById(99L)).thenThrow(new ResourceNotFoundException("Order not found with id 99"));

        mockMvc.perform(get("/api/v1/orders/{id}", 99L).with(anonymous()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void _04_ShouldReturnUnauthorized_WhenCreatingOrderWithoutAuth() throws Exception {
        OrderRequest request = new OrderRequest(1L, 1L, 2, null);

        mockMvc.perform(post("/api/v1/orders")
                        .with(anonymous())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data.title").value("Unauthorized"));
    }

    @Test
    void _05_ShouldReturnCreated_WhenCreatingOrderWithValidToken() throws Exception {
        mockValidToken();
        OrderRequest request = new OrderRequest(1L, 1L, 2, null);
        when(orderService.create(eq(request))).thenReturn(new OrderResponse(
                1L, 1L, 1L, 2, BigDecimal.valueOf(200), OrderStatus.PENDING, OrderPriority.STANDARD));

        mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + VALID_TOKEN)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.quantity").value(2));
    }

    @Test
    void _06_ShouldReturnBadRequest_WhenCreatingOrderWithZeroQuantity() throws Exception {
        mockValidToken();
        OrderRequest request = new OrderRequest(1L, 1L, 0, null);

        mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + VALID_TOKEN)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void _07_ShouldReturnUnprocessableEntity_WhenStockInsufficient() throws Exception {
        mockValidToken();
        OrderRequest request = new OrderRequest(1L, 1L, 1000, null);
        when(orderService.create(eq(request)))
                .thenThrow(new BusinessRuleException("Insufficient stock for product 1"));

        mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + VALID_TOKEN)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.success").value(false));
    }
}
