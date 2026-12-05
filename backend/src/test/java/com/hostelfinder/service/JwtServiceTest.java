package com.hostelfinder.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-key-that-is-long-enough-0123456789";

    private JwtService newService(String secret, long accessMs) {
        JwtService service = new JwtService();
        ReflectionTestUtils.setField(service, "jwtSecret", secret);
        ReflectionTestUtils.setField(service, "jwtExpiration", accessMs);
        ReflectionTestUtils.setField(service, "refreshExpiration", 60_000L);
        service.init();
        return service;
    }

    private UserDetails user() {
        return User.withUsername("student@example.com").password("x").roles("USER").build();
    }

    @Test
    void accessToken_carriesSubjectAndRole() {
        JwtService service = newService(SECRET, 60_000L);
        String token = service.generateAccessToken(user(), "OWNER");

        Claims claims = service.parseAccessToken(token);

        assertThat(claims.getSubject()).isEqualTo("student@example.com");
        assertThat(claims.get("role", String.class)).isEqualTo("OWNER");
    }

    @Test
    void refreshToken_isRejectedAsAccessToken() {
        JwtService service = newService(SECRET, 60_000L);
        String refresh = service.generateRefreshToken(user());

        assertThatThrownBy(() -> service.parseAccessToken(refresh)).isInstanceOf(JwtException.class);
    }

    @Test
    void expiredToken_isRejected() {
        JwtService service = newService(SECRET, -1_000L);
        String token = service.generateAccessToken(user(), "USER");

        assertThatThrownBy(() -> service.parseAccessToken(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void tamperedToken_isRejected() {
        JwtService service = newService(SECRET, 60_000L);
        String token = service.generateAccessToken(user(), "USER");
        String tampered = token.substring(0, token.length() - 3) + (token.endsWith("aaa") ? "bbb" : "aaa");

        assertThatThrownBy(() -> service.parseAccessToken(tampered)).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenSignedWithOtherSecret_isRejected() {
        String token = newService("another-secret-key-that-is-also-long-enough-987654321", 60_000L)
                .generateAccessToken(user(), "ADMIN");

        assertThatThrownBy(() -> newService(SECRET, 60_000L).parseAccessToken(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void shortSecret_failsFast() {
        assertThatThrownBy(() -> newService("too-short", 60_000L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32");
    }
}
