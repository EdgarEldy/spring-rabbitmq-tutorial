package com.edgareldy.springrabbitmqtutorial.orderservice.service.impl;

import com.edgareldy.springrabbitmqtutorial.common.exception.BusinessRuleException;
import com.edgareldy.springrabbitmqtutorial.common.security.JwtService;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.auth.AuthResponse;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.auth.LoginRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.auth.RegisterRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.User;
import com.edgareldy.springrabbitmqtutorial.orderservice.repository.UserRepository;
import com.edgareldy.springrabbitmqtutorial.orderservice.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Default {@link AuthService} implementation. {@code login} delegates
 * credential checking to Spring Security's {@link AuthenticationManager}
 * (backed by {@code UserDetailsServiceImpl} and {@code PasswordEncoder}),
 * which throws {@code BadCredentialsException} on a mismatch; both
 * operations issue the same {@code common-lib} {@link JwtService} token
 * inventory-service later validates.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@Service
@RequiredArgsConstructor
@Transactional
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    @Override
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.username())) {
            throw new BusinessRuleException("Username is already in use");
        }
        if (userRepository.existsByEmail(request.email())) {
            throw new BusinessRuleException("Email is already in use");
        }

        User user = User.builder()
                .username(request.username())
                .email(request.email())
                .passwordDigest(passwordEncoder.encode(request.password()))
                .build();
        userRepository.save(user);

        return new AuthResponse(jwtService.generateToken(user.getUsername()));
    }

    @Override
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password()));
        return new AuthResponse(jwtService.generateToken(request.username()));
    }
}
