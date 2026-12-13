package com.acvs.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.acvs.entity.AccountStatus;
import com.acvs.entity.Role;
import com.acvs.entity.User;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;

class JwtServiceTest {

    private static final String TEST_SECRET =
            "unit-test-jwt-secret-key-at-least-32-bytes-long";

    @Test
    void generatesAndValidatesTokenForActiveUser() {
        JwtService jwtService = new JwtService(TEST_SECRET, 3600000L);
        jwtService.init();

        User user = createUser("student@example.edu", Role.STUDENT, AccountStatus.ACTIVE);
        String token = jwtService.generateToken(user);

        assertThat(jwtService.extractUsername(token)).isEqualTo("student@example.edu");
        assertThat(jwtService.isTokenValid(token, new CustomUserDetails(user))).isTrue();
    }

    @Test
    void rejectsExpiredToken() {
        JwtService jwtService = new JwtService(TEST_SECRET, 1L);
        jwtService.init();

        User user = createUser("student@example.edu", Role.STUDENT, AccountStatus.ACTIVE);
        String token = jwtService.generateToken(user);

        try {
            Thread.sleep(20L);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }

        assertThatThrownBy(() -> jwtService.extractUsername(token))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void rejectsTamperedToken() {
        JwtService jwtService = new JwtService(TEST_SECRET, 3600000L);
        jwtService.init();

        User user = createUser("student@example.edu", Role.STUDENT, AccountStatus.ACTIVE);
        String token = jwtService.generateToken(user);
        String tampered = token.substring(0, token.length() - 4) + "abcd";

        assertThatThrownBy(() -> jwtService.extractUsername(tampered))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void failsFastWhenSecretMissingOrTooShort() {
        JwtService blankSecretService = new JwtService("   ", 3600000L);
        assertThatThrownBy(blankSecretService::init)
                .isInstanceOf(IllegalStateException.class);

        JwtService shortSecretService = new JwtService("too-short-secret", 3600000L);
        assertThatThrownBy(shortSecretService::init)
                .isInstanceOf(IllegalStateException.class);
    }

    private User createUser(String email, Role role, AccountStatus status) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", 101L);
        user.setFullName("Test Student");
        user.setEmail(email);
        user.setPasswordHash("$2a$12$dummyhashvalueforunitestingonly0000000000000000000");
        user.setRole(role);
        user.setStatus(status);
        return user;
    }
}
