package com.edgareldy.springrabbitmqtutorial.orderservice.controller;

import com.edgareldy.springrabbitmqtutorial.common.dto.ApiResponse;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.auth.AuthResponse;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.auth.LoginRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.auth.RegisterRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The only two public, non-catalog endpoints order-service exposes:
 * registration and login. Delegates every operation to {@link AuthService};
 * no business logic lives here.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(authService.register(request), "Registration successful"));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(ApiResponse.success(authService.login(request), "Login successful"));
    }
}
