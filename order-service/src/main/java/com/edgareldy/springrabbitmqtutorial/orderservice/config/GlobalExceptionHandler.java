package com.edgareldy.springrabbitmqtutorial.orderservice.config;

import com.edgareldy.springrabbitmqtutorial.common.dto.ApiResponse;
import com.edgareldy.springrabbitmqtutorial.common.exception.BaseExceptionHandler;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * order-service's exception handler: the shared handlers from
 * {@link BaseExceptionHandler}, plus the login-specific
 * {@link BadCredentialsException} this service's {@code AuthenticationManager}
 * throws on a wrong username/password.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends BaseExceptionHandler {

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ApiResponse<ProblemDetail>> handleBadCredentials(
            BadCredentialsException ex, HttpServletRequest request) {
        return buildResponse(HttpStatus.UNAUTHORIZED, "Invalid username or password", request, null);
    }
}
