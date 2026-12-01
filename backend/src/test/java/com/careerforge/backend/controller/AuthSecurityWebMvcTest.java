package com.careerforge.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerforge.backend.dto.AuthResponse;
import com.careerforge.backend.dto.MessageResponse;
import com.careerforge.backend.dto.UserResponse;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.exception.DuplicateEmailException;
import com.careerforge.backend.exception.GlobalExceptionHandler;
import com.careerforge.backend.exception.InvalidCredentialsException;
import com.careerforge.backend.repository.UserRepository;
import com.careerforge.backend.security.JwtAuthenticationFilter;
import com.careerforge.backend.security.JwtService;
import com.careerforge.backend.security.SecurityConfig;
import com.careerforge.backend.service.AuthService;
import com.careerforge.backend.service.MlPredictionService;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({AuthController.class, HealthController.class})
@Import({SecurityConfig.class, JwtService.class, JwtAuthenticationFilter.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
    "jwt.secret=test-jwt-secret-key-with-at-least-thirty-two-bytes",
    "jwt.expiration=86400000"
})
class AuthSecurityWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private MlPredictionService mlPredictionService;

    @MockitoBean
    private UserRepository userRepository;

    @Test
    void healthEndpoint_isPublic() throws Exception {
        mockMvc.perform(get("/api/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.service").value("CareerForge Backend"));
    }

    @Test
    void registerEndpoint_returnsCreatedOnValidInput() throws Exception {
        when(authService.register(any())).thenReturn(new MessageResponse("Registration successful"));

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Negesh Bala M\",\"email\":\"negesh@example.com\",\"password\":\"Password123\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.message").value("Registration successful"));
    }

    @Test
    void registerEndpoint_returnsConflictOnDuplicateEmail() throws Exception {
        when(authService.register(any())).thenThrow(new DuplicateEmailException("Email already registered"));

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Negesh Bala M\",\"email\":\"negesh@example.com\",\"password\":\"Password123\"}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("Email already registered"));
    }

    @Test
    void registerEndpoint_returnsBadRequestOnValidationFailure() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"\",\"email\":\"bad-email\",\"password\":\"short\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Validation failed"))
            .andExpect(jsonPath("$.errors.name").exists())
            .andExpect(jsonPath("$.errors.email").exists())
            .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void loginEndpoint_returnsTokenAndUser() throws Exception {
        UUID userId = UUID.randomUUID();
        UserResponse userResponse = UserResponse.builder()
            .id(userId)
            .name("Negesh Bala M")
            .email("negesh@example.com")
            .build();
        when(authService.login(any()))
            .thenReturn(AuthResponse.builder().token("signed.jwt.token").user(userResponse).build());

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"negesh@example.com\",\"password\":\"Password123\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").value("signed.jwt.token"))
            .andExpect(jsonPath("$.user.id").value(userId.toString()))
            .andExpect(jsonPath("$.user.name").value("Negesh Bala M"))
            .andExpect(jsonPath("$.user.email").value("negesh@example.com"))
            .andExpect(jsonPath("$.user.passwordHash").doesNotExist());
    }

    @Test
    void loginEndpoint_returnsUnauthorizedOnInvalidCredentials() throws Exception {
        when(authService.login(any())).thenThrow(new InvalidCredentialsException("Invalid email or password"));

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"negesh@example.com\",\"password\":\"WrongPass\"}"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void protectedEndpoint_withoutJwt_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message").value("Unauthorized"));
    }

    @Test
    void meEndpoint_withValidJwt_returnsCurrentUserWithoutPasswordHash() throws Exception {
        UUID userId = UUID.randomUUID();
        User user = User.builder()
            .id(userId)
            .name("Negesh Bala M")
            .email("negesh@example.com")
            .passwordHash("$2a$10$secretHashShouldNeverAppear")
            .build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(authService.toUserResponse(user)).thenReturn(
            UserResponse.builder().id(userId).name("Negesh Bala M").email("negesh@example.com").build()
        );

        String token = jwtService.generateToken(user);

        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(userId.toString()))
            .andExpect(jsonPath("$.name").value("Negesh Bala M"))
            .andExpect(jsonPath("$.email").value("negesh@example.com"))
            .andExpect(jsonPath("$.passwordHash").doesNotExist())
            .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void logoutEndpoint_withValidJwt_returnsLogoutSuccessful() throws Exception {
        UUID userId = UUID.randomUUID();
        User user = User.builder()
            .id(userId)
            .name("Negesh Bala M")
            .email("negesh@example.com")
            .passwordHash("hashed")
            .build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(authService.logout()).thenReturn(new MessageResponse("Logout successful"));

        String token = jwtService.generateToken(user);

        mockMvc.perform(post("/api/auth/logout")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").value("Logout successful"));
    }
}
