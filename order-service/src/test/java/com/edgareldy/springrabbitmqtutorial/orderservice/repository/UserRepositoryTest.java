package com.edgareldy.springrabbitmqtutorial.orderservice.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.edgareldy.springrabbitmqtutorial.orderservice.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@code @DataJpaTest} slice for {@link UserRepository} against a real
 * PostgreSQL instance started with Testcontainers, so Flyway's {@code V1}
 * migration applies for real and its {@code UNIQUE} constraints on
 * {@code username}/{@code email} are exercised the same way they would be in
 * production, not against an in-memory substitute.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers
class UserRepositoryTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void registerDatasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private UserRepository userRepository;

    private User newUser(String username, String email) {
        return User.builder()
                .username(username)
                .email(email)
                .passwordDigest("hashed-password")
                .build();
    }

    @Test
    void _01_ShouldFindUserByUsername_WhenUserExists() {
        userRepository.saveAndFlush(newUser("jdoe", "jdoe@example.com"));

        assertThat(userRepository.findByUsername("jdoe"))
                .isPresent()
                .get()
                .extracting(User::getEmail)
                .isEqualTo("jdoe@example.com");
    }

    @Test
    void _02_ShouldReturnEmpty_WhenUsernameMissing() {
        assertThat(userRepository.findByUsername("unknown")).isEmpty();
    }

    @Test
    void _03_ShouldReturnTrue_WhenUsernameAlreadyExists() {
        userRepository.saveAndFlush(newUser("jdoe", "jdoe@example.com"));

        assertThat(userRepository.existsByUsername("jdoe")).isTrue();
        assertThat(userRepository.existsByUsername("unknown")).isFalse();
    }

    @Test
    void _04_ShouldReturnTrue_WhenEmailAlreadyExists() {
        userRepository.saveAndFlush(newUser("jdoe", "jdoe@example.com"));

        assertThat(userRepository.existsByEmail("jdoe@example.com")).isTrue();
        assertThat(userRepository.existsByEmail("unknown@example.com")).isFalse();
    }

    @Test
    void _05_ShouldThrowDataIntegrityViolation_WhenUsernameDuplicated() {
        userRepository.saveAndFlush(newUser("jdoe", "jdoe@example.com"));

        assertThatThrownBy(() -> userRepository.saveAndFlush(newUser("jdoe", "other@example.com")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void _06_ShouldThrowDataIntegrityViolation_WhenEmailDuplicated() {
        userRepository.saveAndFlush(newUser("jdoe", "jdoe@example.com"));

        assertThatThrownBy(() -> userRepository.saveAndFlush(newUser("other", "jdoe@example.com")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
