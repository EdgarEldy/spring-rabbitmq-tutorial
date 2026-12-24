package com.edgareldy.springrabbitmqtutorial.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link JwtService}. No Spring context: the class only
 * needs its two constructor arguments, normally bound from
 * {@code jwt.secret}/{@code jwt.expiration-ms}.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
class JwtServiceTest {

    private static final String SECRET = "unit-test-jwt-secret-at-least-32-bytes-long-0123456789";
    private static final long EXPIRATION_MS = 3600000L;

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(SECRET, EXPIRATION_MS);
    }

    @Test
    void _01_ShouldEncodeUsernameAsSubject_WhenGeneratingToken() {
        String token = jwtService.generateToken("ada");

        assertThat(jwtService.extractUsername(token)).isEqualTo("ada");
    }

    @Test
    void _02_ShouldReturnTrue_WhenValidatingATokenItSigned() {
        String token = jwtService.generateToken("ada");

        assertThat(jwtService.validateToken(token)).isTrue();
    }

    @Test
    void _03_ShouldReturnFalse_WhenValidatingAMalformedToken() {
        assertThat(jwtService.validateToken("not-a-jwt")).isFalse();
    }

    @Test
    void _04_ShouldReturnFalse_WhenValidatingATokenSignedWithAnotherSecret() {
        JwtService otherSecretService = new JwtService(
                "a-completely-different-unit-test-secret-0123456789abcdef", EXPIRATION_MS);
        String token = otherSecretService.generateToken("ada");

        assertThat(jwtService.validateToken(token)).isFalse();
    }

    @Test
    void _05_ShouldReturnFalse_WhenValidatingAnExpiredToken() {
        JwtService shortLivedService = new JwtService(SECRET, -1000L);
        String token = shortLivedService.generateToken("ada");

        assertThat(jwtService.validateToken(token)).isFalse();
    }
}
