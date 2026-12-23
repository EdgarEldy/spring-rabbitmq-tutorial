package com.edgareldy.springrabbitmqtutorial.common.exception;

/**
 * Thrown by a service implementation, in either order-service or
 * inventory-service, when an operation violates a domain rule (e.g.
 * creating an order for more than the cached stock quantity, or
 * decrementing stock below zero). Caught by {@link BaseExceptionHandler}
 * and translated into a 422 response.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
