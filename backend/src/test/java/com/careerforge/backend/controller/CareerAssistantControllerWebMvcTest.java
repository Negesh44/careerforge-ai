package com.careerforge.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerforge.backend.dto.career.CareerChatResponse;
import com.careerforge.backend.dto.career.CareerSourceDto;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.exception.GlobalExceptionHandler;
import com.careerforge.backend.exception.MlServiceUnavailableException;
import com.careerforge.backend.repository.UserRepository;
import com.careerforge.backend.security.JwtAuthenticationFilter;
import com.careerforge.backend.security.JwtService;
import com.careerforge.backend.security.SecurityConfig;
import com.careerforge.backend.service.CareerAssistantService;
import java.util.List;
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

@WebMvcTest(CareerAssistantController.class)
@Import({
    SecurityConfig.class,
    JwtService.class,
    JwtAuthenticationFilter.class,
    GlobalExceptionHandler.class,
})
@TestPropertySource(properties = {
    "jwt.secret=test-jwt-secret-key-with-at-least-thirty-two-bytes",
    "jwt.expiration=86400000"
})
class CareerAssistantControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private CareerAssistantService careerAssistantService;

    @MockitoBean
    private UserRepository userRepository;

    private String issueToken(UUID userId, String email) {
        User user = User.builder()
            .id(userId)
            .name("Student")
            .email(email)
            .passwordHash("hashed")
            .build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        return jwtService.generateToken(user);
    }

    @Test
    void careerChat_withoutJwt_returns401() throws Exception {
        mockMvc.perform(post("/api/career/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"How do I prepare for placements?\"}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void careerChat_authenticated_returnsAnswerAndSources() throws Exception {
        UUID userId = UUID.randomUUID();
        String token = issueToken(userId, "student@example.com");

        when(careerAssistantService.chat(any(User.class), any()))
            .thenReturn(
                CareerChatResponse.builder()
                    .answer("Optimize your resume with single-column formatting and focus on Dynamic Programming.")
                    .sources(List.of(
                        CareerSourceDto.builder()
                            .document("resume/ats-optimization.md")
                            .topic("Resume ATS Optimization")
                            .category("Resume")
                            .source("Resume / Resume ATS Optimization")
                            .score(0.84)
                            .build()
                    ))
                    .grounded(true)
                    .userContextUsed(List.of("DSA Analytics", "Resume ATS"))
                    .build()
            );

        mockMvc.perform(post("/api/career/chat")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"How can I improve my placement readiness?\",\"topK\":5}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.answer").value("Optimize your resume with single-column formatting and focus on Dynamic Programming."))
            .andExpect(jsonPath("$.grounded").value(true))
            .andExpect(jsonPath("$.sources[0].source").value("Resume / Resume ATS Optimization"))
            .andExpect(jsonPath("$.userContextUsed[0]").value("DSA Analytics"));
    }

    @Test
    void careerChat_invalidInput_returns400() throws Exception {
        String token = issueToken(UUID.randomUUID(), "student@example.com");

        mockMvc.perform(post("/api/career/chat")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"   \",\"topK\":25}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Validation failed"));
    }

    @Test
    void careerChat_serviceUnavailable_returns503() throws Exception {
        String token = issueToken(UUID.randomUUID(), "student@example.com");
        when(careerAssistantService.chat(any(User.class), any()))
            .thenThrow(new MlServiceUnavailableException("Career Assistant service or LLM provider is currently unavailable"));

        mockMvc.perform(post("/api/career/chat")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"What makes a resume ATS friendly?\"}"))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.message").value("Career Assistant service or LLM provider is currently unavailable"));
    }
}
