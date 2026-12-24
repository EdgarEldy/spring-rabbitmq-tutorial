package com.edgareldy.springrabbitmqtutorial.orderservice.controller;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.edgareldy.springrabbitmqtutorial.common.exception.BusinessRuleException;
import com.edgareldy.springrabbitmqtutorial.common.security.JwtService;
import com.edgareldy.springrabbitmqtutorial.common.security.RestAccessDeniedHandler;
import com.edgareldy.springrabbitmqtutorial.common.security.RestAuthenticationEntryPoint;
import com.edgareldy.springrabbitmqtutorial.orderservice.config.SecurityConfig;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.auth.AuthResponse;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.auth.LoginRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.auth.RegisterRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.service.AuthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;

/**
 * {@code @WebMvcTest} slice for {@link AuthController}, run with the real
 * {@link SecurityConfig} filter chain: {@code /api/v1/auth/**} is public, so
 * no JWT is needed to reach either endpoint.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@ExtendWith(SpringExtension.class)
@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, RestAuthenticationEntryPoint.class, RestAccessDeniedHandler.class})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void _01_ShouldReturnCreated_WhenRegisteringNewUser() throws Exception {
        RegisterRequest request = new RegisterRequest("jdoe", "jdoe@example.com", "password123");
        when(authService.register(eq(request))).thenReturn(new AuthResponse("jwt-token"));

        mockMvc.perform(post("/api/v1/auth/register")
                        .with(anonymous())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.token").value("jwt-token"));
    }

    @Test
    void _02_ShouldReturnBadRequest_WhenRegisteringWithShortPassword() throws Exception {
        RegisterRequest request = new RegisterRequest("jdoe", "jdoe@example.com", "short");

        mockMvc.perform(post("/api/v1/auth/register")
                        .with(anonymous())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void _03_ShouldReturnUnprocessableEntity_WhenRegisteringWithExistingUsername() throws Exception {
        RegisterRequest request = new RegisterRequest("jdoe", "jdoe@example.com", "password123");
        when(authService.register(eq(request))).thenThrow(new BusinessRuleException("Username is already in use"));

        mockMvc.perform(post("/api/v1/auth/register")
                        .with(anonymous())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void _04_ShouldReturnOk_WhenLoginCredentialsValid() throws Exception {
        LoginRequest request = new LoginRequest("jdoe", "password123");
        when(authService.login(eq(request))).thenReturn(new AuthResponse("jwt-token"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(anonymous())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").value("jwt-token"));
    }

    @Test
    void _05_ShouldReturnUnauthorized_WhenLoginCredentialsInvalid() throws Exception {
        LoginRequest request = new LoginRequest("jdoe", "wrong-password");
        when(authService.login(eq(request))).thenThrow(new BadCredentialsException("Bad credentials"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(anonymous())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }
}
