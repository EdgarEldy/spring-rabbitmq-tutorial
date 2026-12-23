package com.edgareldy.springrabbitmqtutorial.orderservice.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.edgareldy.springrabbitmqtutorial.common.exception.BusinessRuleException;
import com.edgareldy.springrabbitmqtutorial.common.security.JwtService;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.auth.AuthResponse;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.auth.LoginRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.auth.RegisterRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.User;
import com.edgareldy.springrabbitmqtutorial.orderservice.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Unit tests for {@link AuthServiceImpl}, with {@link UserRepository},
 * {@link PasswordEncoder}, {@link AuthenticationManager} and
 * {@link JwtService} mocked.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthServiceImpl authService;

    @Test
    void _01_ShouldThrowBusinessRuleException_WhenUsernameAlreadyInUse() {
        RegisterRequest request = new RegisterRequest("jdoe", "jdoe@example.com", "password123");
        when(userRepository.existsByUsername("jdoe")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(BusinessRuleException.class);

        verify(userRepository, never()).save(any());
    }

    @Test
    void _02_ShouldThrowBusinessRuleException_WhenEmailAlreadyInUse() {
        RegisterRequest request = new RegisterRequest("jdoe", "jdoe@example.com", "password123");
        when(userRepository.existsByUsername("jdoe")).thenReturn(false);
        when(userRepository.existsByEmail("jdoe@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(BusinessRuleException.class);

        verify(userRepository, never()).save(any());
    }

    @Test
    void _03_ShouldHashPasswordAndReturnToken_WhenRegisteringNewUser() {
        RegisterRequest request = new RegisterRequest("jdoe", "jdoe@example.com", "password123");
        when(userRepository.existsByUsername("jdoe")).thenReturn(false);
        when(userRepository.existsByEmail("jdoe@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("hashed-password");
        when(jwtService.generateToken("jdoe")).thenReturn("jwt-token");

        AuthResponse response = authService.register(request);

        assertThat(response).isEqualTo(new AuthResponse("jwt-token"));

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getPasswordDigest()).isEqualTo("hashed-password");
        assertThat(userCaptor.getValue().getUsername()).isEqualTo("jdoe");
    }

    @Test
    void _04_ShouldReturnToken_WhenLoginCredentialsValid() {
        LoginRequest request = new LoginRequest("jdoe", "password123");
        when(jwtService.generateToken("jdoe")).thenReturn("jwt-token");

        AuthResponse response = authService.login(request);

        assertThat(response).isEqualTo(new AuthResponse("jwt-token"));

        ArgumentCaptor<UsernamePasswordAuthenticationToken> tokenCaptor =
                ArgumentCaptor.forClass(UsernamePasswordAuthenticationToken.class);
        verify(authenticationManager).authenticate(tokenCaptor.capture());
        assertThat(tokenCaptor.getValue().getPrincipal()).isEqualTo("jdoe");
        assertThat(tokenCaptor.getValue().getCredentials()).isEqualTo("password123");
    }

    @Test
    void _05_ShouldPropagateBadCredentials_WhenLoginCredentialsInvalid() {
        LoginRequest request = new LoginRequest("jdoe", "wrong-password");
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("Bad credentials"));

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BadCredentialsException.class);

        verify(jwtService, never()).generateToken(any());
    }
}
