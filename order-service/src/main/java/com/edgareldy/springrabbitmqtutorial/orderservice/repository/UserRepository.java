package com.edgareldy.springrabbitmqtutorial.orderservice.repository;

import com.edgareldy.springrabbitmqtutorial.orderservice.entity.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link User}, with the lookups
 * {@code AuthServiceImpl} needs for registration (uniqueness checks) and
 * login (loading the user to verify its password and issue a JWT).
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);
}
