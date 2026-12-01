package com.careerforge.backend.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careerforge.backend.entity.User;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String TEST_SECRET = "test-jwt-secret-key-with-at-least-thirty-two-bytes";

    @Test
    void generateAndValidateToken_succeedsAndExtractsClaims() {
        JwtService jwtService = new JwtService(TEST_SECRET, 86400000L);
        UUID userId = UUID.randomUUID();
        User user = User.builder()
            .id(userId)
            .name("Negesh Bala M")
            .email("negesh@example.com")
            .passwordHash("hashed")
            .build();

        String token = jwtService.generateToken(user);

        assertThat(token).isNotBlank();
        assertThat(jwtService.isTokenValid(token)).isTrue();
        assertThat(jwtService.extractUserId(token)).isEqualTo(userId);
        assertThat(jwtService.extractEmail(token)).isEqualTo("negesh@example.com");
    }

    @Test
    void isTokenValid_returnsFalseForTamperedToken() {
        JwtService jwtService = new JwtService(TEST_SECRET, 86400000L);
        User user = User.builder()
            .id(UUID.randomUUID())
            .name("Negesh Bala M")
            .email("negesh@example.com")
            .passwordHash("hashed")
            .build();

        String token = jwtService.generateToken(user);
        String tampered = token.substring(0, token.length() - 4) + "abcd";

        assertThat(jwtService.isTokenValid(tampered)).isFalse();
    }

    @Test
    void isTokenValid_returnsFalseForExpiredToken() throws InterruptedException {
        JwtService jwtService = new JwtService(TEST_SECRET, 1L);
        User user = User.builder()
            .id(UUID.randomUUID())
            .name("Negesh Bala M")
            .email("negesh@example.com")
            .passwordHash("hashed")
            .build();

        String token = jwtService.generateToken(user);
        Thread.sleep(20L);

        assertThat(jwtService.isTokenValid(token)).isFalse();
    }

    @Test
    void constructor_rejectsShortSecret() {
        assertThatThrownBy(() -> new JwtService("short-secret", 86400000L))
            .isInstanceOf(IllegalStateException.class);
    }
}
