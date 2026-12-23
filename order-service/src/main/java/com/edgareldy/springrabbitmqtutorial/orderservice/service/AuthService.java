package com.edgareldy.springrabbitmqtutorial.orderservice.service;

import com.edgareldy.springrabbitmqtutorial.orderservice.dto.auth.AuthResponse;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.auth.LoginRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.auth.RegisterRequest;

/**
 * Registration and login, the only two public endpoints order-service
 * exposes besides {@code GET}.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public interface AuthService {

    AuthResponse register(RegisterRequest request);

    AuthResponse login(LoginRequest request);
}
