package com.edgareldy.springrabbitmqtutorial.common.exception;

/**
 * Thrown by a service implementation, in either order-service or
 * inventory-service, when a requested entity does not exist (e.g. looking
 * up a Product by an id that is not in the database). Caught by
 * {@link BaseExceptionHandler} and translated into a 404 response.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
