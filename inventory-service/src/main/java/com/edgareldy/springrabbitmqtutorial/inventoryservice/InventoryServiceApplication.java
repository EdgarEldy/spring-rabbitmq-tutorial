package com.edgareldy.springrabbitmqtutorial.inventoryservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point for inventory-service: the RabbitMQ consumer and the one JWT-protected read
 * endpoint exposing the authoritative stock, in the spring-rabbitmq-tutorial monorepo.
 * {@code scanBasePackages} widens the single scan {@code @SpringBootApplication} already
 * declares to the shared {@code com.edgareldy.springrabbitmqtutorial} root package, not just
 * this service's own subpackage, so common-lib's {@code JwtService} and other
 * {@code @Component} beans are picked up. A separate, explicit {@code @ComponentScan}
 * annotation must never be added alongside {@code @SpringBootApplication} here: that would
 * register a second scan with no {@code TypeExcludeFilter}, silently defeating
 * {@code @WebMvcTest} slicing for every controller test in this module, exactly as it did on
 * order-service before being fixed there.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@SpringBootApplication(scanBasePackages = "com.edgareldy.springrabbitmqtutorial")
public class InventoryServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(InventoryServiceApplication.class, args);
    }
}
