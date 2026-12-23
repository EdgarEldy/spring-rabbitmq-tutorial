package com.edgareldy.springrabbitmqtutorial.orderservice.config;

import com.edgareldy.springrabbitmqtutorial.common.exception.BaseExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * order-service's exception handler, currently just the shared handlers
 * from {@link BaseExceptionHandler}. feature/order-service adds handlers
 * for its own JWT/Spring Security exceptions once those exist.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends BaseExceptionHandler {
}
