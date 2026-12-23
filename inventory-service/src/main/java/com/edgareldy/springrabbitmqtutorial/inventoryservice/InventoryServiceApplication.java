package com.edgareldy.springrabbitmqtutorial.inventoryservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

/**
 * Entry point for inventory-service: the RabbitMQ consumer and the one JWT-protected read
 * endpoint exposing the authoritative stock, in the spring-rabbitmq-tutorial monorepo.
 * {@code @ComponentScan} is widened to the shared
 * {@code com.edgareldy.springrabbitmqtutorial} root package, not just this service's own
 * subpackage, so common-lib's {@code JwtService} and other {@code @Component} beans are
 * picked up: the default scan base is this class's own package only.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@SpringBootApplication
@ComponentScan(basePackages = "com.edgareldy.springrabbitmqtutorial")
public class InventoryServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(InventoryServiceApplication.class, args);
    }
}
