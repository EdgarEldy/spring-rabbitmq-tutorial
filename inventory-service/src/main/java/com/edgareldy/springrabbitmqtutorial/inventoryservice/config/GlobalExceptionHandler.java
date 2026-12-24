package com.edgareldy.springrabbitmqtutorial.inventoryservice.config;

import com.edgareldy.springrabbitmqtutorial.common.exception.BaseExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * inventory-service's exception handler, reusing only the shared handlers
 * from {@link BaseExceptionHandler}. A missing or invalid JWT never reaches
 * a controller here: it is rejected by the security filter chain itself,
 * so no additional handler is needed for that case.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends BaseExceptionHandler {
}
