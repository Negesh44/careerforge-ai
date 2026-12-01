package com.careerforge.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.careerforge.backend.dto.AuthResponse;
import com.careerforge.backend.dto.LoginRequest;
import com.careerforge.backend.dto.MessageResponse;
import com.careerforge.backend.dto.RegisterRequest;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.exception.DuplicateEmailException;
import com.careerforge.backend.exception.InvalidCredentialsException;
import com.careerforge.backend.repository.UserRepository;
import com.careerforge.backend.security.JwtService;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String TEST_SECRET = "test-jwt-secret-key-with-at-least-thirty-two-bytes";

    @Mock
    private UserRepository userRepository;

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        jwtService = new JwtService(TEST_SECRET, 86400000L);
        authService = new AuthService(userRepository, passwordEncoder, jwtService);
    }

    @Test
    void register_hashesPasswordWithBcryptAndSavesUser() {
        RegisterRequest request = new RegisterRequest("Negesh Bala M", "Negesh@Example.com", "Password123");
        when(userRepository.findByEmail("negesh@example.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MessageResponse response = authService.register(request);

        assertThat(response.getMessage()).isEqualTo("Registration successful");
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User saved = userCaptor.getValue();
        assertThat(saved.getName()).isEqualTo("Negesh Bala M");
        assertThat(saved.getEmail()).isEqualTo("negesh@example.com");
        assertThat(saved.getPasswordHash()).isNotEqualTo("Password123");
        assertThat(passwordEncoder.matches("Password123", saved.getPasswordHash())).isTrue();
    }

    @Test
    void register_throwsDuplicateEmailExceptionWhenEmailExists() {
        RegisterRequest request = new RegisterRequest("Negesh Bala M", "negesh@example.com", "Password123");
        when(userRepository.findByEmail("negesh@example.com"))
            .thenReturn(Optional.of(User.builder().id(UUID.randomUUID()).email("negesh@example.com").build()));

        assertThatThrownBy(() -> authService.register(request))
            .isInstanceOf(DuplicateEmailException.class)
            .hasMessage("Email already registered");

        verify(userRepository, never()).save(any());
    }

    @Test
    void login_returnsJwtAndUserWhenCredentialsAreValid() {
        UUID userId = UUID.randomUUID();
        User user = User.builder()
            .id(userId)
            .name("Negesh Bala M")
            .email("negesh@example.com")
            .passwordHash(passwordEncoder.encode("Password123"))
            .build();
        when(userRepository.findByEmail("negesh@example.com")).thenReturn(Optional.of(user));

        AuthResponse response = authService.login(new LoginRequest("negesh@example.com", "Password123"));

        assertThat(response.getToken()).isNotBlank();
        assertThat(jwtService.isTokenValid(response.getToken())).isTrue();
        assertThat(jwtService.extractUserId(response.getToken())).isEqualTo(userId);
        assertThat(response.getUser().getId()).isEqualTo(userId);
        assertThat(response.getUser().getName()).isEqualTo("Negesh Bala M");
        assertThat(response.getUser().getEmail()).isEqualTo("negesh@example.com");
    }

    @Test
    void login_throwsInvalidCredentialsWhenPasswordIsWrong() {
        User user = User.builder()
            .id(UUID.randomUUID())
            .name("Negesh Bala M")
            .email("negesh@example.com")
            .passwordHash(passwordEncoder.encode("Password123"))
            .build();
        when(userRepository.findByEmail("negesh@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("negesh@example.com", "WrongPassword")))
            .isInstanceOf(InvalidCredentialsException.class)
            .hasMessage("Invalid email or password");
    }

    @Test
    void logout_returnsLogoutSuccessful() {
        MessageResponse response = authService.logout();
        assertThat(response.getMessage()).isEqualTo("Logout successful");
    }
}
