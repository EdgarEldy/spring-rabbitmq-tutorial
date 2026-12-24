package com.edgareldy.springrabbitmqtutorial.inventoryservice.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.edgareldy.springrabbitmqtutorial.common.exception.ResourceNotFoundException;
import com.edgareldy.springrabbitmqtutorial.common.security.JwtService;
import com.edgareldy.springrabbitmqtutorial.common.security.RestAccessDeniedHandler;
import com.edgareldy.springrabbitmqtutorial.common.security.RestAuthenticationEntryPoint;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.config.SecurityConfig;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.dto.stock.StockResponse;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.service.StockService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;

/**
 * {@code @WebMvcTest} slice for {@link StockController}, run with the real
 * {@link SecurityConfig} filter chain: unlike order-service, every route
 * here requires a valid JWT, simulated by mocking {@link JwtService} rather
 * than issuing a real token. There is no {@code UserDetailsService} to mock,
 * unlike order-service's equivalent test, since {@code JwtAuthFilter} here
 * never loads a user.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@ExtendWith(SpringExtension.class)
@WebMvcTest(StockController.class)
@Import({SecurityConfig.class, RestAuthenticationEntryPoint.class, RestAccessDeniedHandler.class})
class StockControllerTest {

    private static final String VALID_TOKEN = "valid-token";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private StockService stockService;

    @MockitoBean
    private JwtService jwtService;

    private void mockValidToken() {
        when(jwtService.validateToken(VALID_TOKEN)).thenReturn(true);
        when(jwtService.extractUsername(VALID_TOKEN)).thenReturn("jdoe");
    }

    @Test
    void _01_ShouldReturnUnauthorized_WhenNoTokenProvided() throws Exception {
        mockMvc.perform(get("/api/v1/stock/{productId}", 1L))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data.title").value("Unauthorized"));
    }

    @Test
    void _02_ShouldReturnOk_WhenTokenIsValid() throws Exception {
        mockValidToken();
        when(stockService.findByProductId(1L)).thenReturn(new StockResponse(1L, 10));

        mockMvc.perform(get("/api/v1/stock/{productId}", 1L)
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.productId").value(1))
                .andExpect(jsonPath("$.data.stockQuantity").value(10));
    }

    @Test
    void _03_ShouldReturnNotFound_WhenStockMissing() throws Exception {
        mockValidToken();
        when(stockService.findByProductId(99L))
                .thenThrow(new ResourceNotFoundException("Stock not found for product id 99"));

        mockMvc.perform(get("/api/v1/stock/{productId}", 99L)
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void _04_ShouldReturnUnauthorized_WhenTokenIsInvalid() throws Exception {
        when(jwtService.validateToken("bad-token")).thenReturn(false);

        mockMvc.perform(get("/api/v1/stock/{productId}", 1L)
                        .header("Authorization", "Bearer bad-token"))
                .andExpect(status().isUnauthorized());
    }
}
