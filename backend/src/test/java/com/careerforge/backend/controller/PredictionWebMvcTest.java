package com.careerforge.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerforge.backend.dto.ml.MlHealthResponse;
import com.careerforge.backend.dto.ml.PlacementPredictionResponse;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.exception.GlobalExceptionHandler;
import com.careerforge.backend.exception.MlInvalidResponseException;
import com.careerforge.backend.exception.MlServiceUnavailableException;
import com.careerforge.backend.repository.UserRepository;
import com.careerforge.backend.security.JwtAuthenticationFilter;
import com.careerforge.backend.security.JwtService;
import com.careerforge.backend.security.SecurityConfig;
import com.careerforge.backend.service.MlPredictionService;
import com.careerforge.backend.service.PredictionService;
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

@WebMvcTest({PredictionController.class, HealthController.class})
@Import({
    SecurityConfig.class,
    JwtService.class,
    JwtAuthenticationFilter.class,
    GlobalExceptionHandler.class,
    PredictionService.class,
})
@TestPropertySource(properties = {
    "jwt.secret=test-jwt-secret-key-with-at-least-thirty-two-bytes",
    "jwt.expiration=86400000"
})
class PredictionWebMvcTest {

    private static final String VALID_REQUEST_JSON = """
        {
          "cgpa": 8.2,
          "attendance_percentage": 88,
          "backlogs": 0,
          "dsa_problems_solved": 180,
          "dsa_easy_solved": 90,
          "dsa_medium_solved": 70,
          "dsa_hard_solved": 20,
          "dsa_contest_rating": 1450,
          "projects_count": 4,
          "major_projects_count": 2,
          "github_repositories": 12,
          "github_contributions": 320,
          "mock_interviews": 8,
          "average_interview_score": 78,
          "aptitude_tests_taken": 15,
          "aptitude_average_score": 76,
          "resume_ats_score": 82,
          "technical_skills_count": 10,
          "certifications_count": 3,
          "internships_count": 1,
          "communication_score": 80
        }
        """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private MlPredictionService mlPredictionService;

    @MockitoBean
    private UserRepository userRepository;

    private String issueTokenForMockUser() {
        UUID userId = UUID.randomUUID();
        User user = User.builder()
            .id(userId)
            .name("Negesh Bala M")
            .email("negesh@example.com")
            .passwordHash("hashed")
            .build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        return jwtService.generateToken(user);
    }

    @Test
    void predictPlacementReadiness_withoutJwt_returns401() throws Exception {
        mockMvc.perform(post("/api/predictions/placement-readiness")
                .contentType(MediaType.APPLICATION_JSON)
                .content(VALID_REQUEST_JSON))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message").value("Unauthorized"));

        verify(mlPredictionService, never()).predictPlacementReadiness(any());
    }

    @Test
    void predictPlacementReadiness_withValidJwt_returnsPrediction() throws Exception {
        String token = issueTokenForMockUser();
        PlacementPredictionResponse mlResponse = PlacementPredictionResponse.builder()
            .status("PLACEMENT_READY")
            .readinessScore(82.4)
            .confidence(0.91)
            .recommendations(List.of("Maintain your current preparation cadence"))
            .build();
        when(mlPredictionService.predictPlacementReadiness(any())).thenReturn(mlResponse);

        mockMvc.perform(post("/api/predictions/placement-readiness")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(VALID_REQUEST_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PLACEMENT_READY"))
            .andExpect(jsonPath("$.readiness_score").value(82.4))
            .andExpect(jsonPath("$.confidence").value(0.91))
            .andExpect(jsonPath("$.recommendations[0]").value("Maintain your current preparation cadence"));
    }

    @Test
    void predictPlacementReadiness_withInvalidFeatures_returns400AndSkipsMlCall() throws Exception {
        String token = issueTokenForMockUser();
        String invalidJson = VALID_REQUEST_JSON
            .replace("\"cgpa\": 8.2", "\"cgpa\": 11.5")
            .replace("\"dsa_problems_solved\": 180", "\"dsa_problems_solved\": -5");

        mockMvc.perform(post("/api/predictions/placement-readiness")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidJson))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Validation failed"))
            .andExpect(jsonPath("$.errors.cgpa").exists())
            .andExpect(jsonPath("$.errors.dsaProblemsSolved").exists());

        verify(mlPredictionService, never()).predictPlacementReadiness(any());
    }

    @Test
    void predictPlacementReadiness_whenMlUnavailable_returns503() throws Exception {
        String token = issueTokenForMockUser();
        when(mlPredictionService.predictPlacementReadiness(any()))
            .thenThrow(new MlServiceUnavailableException("ML prediction service is currently unavailable"));

        mockMvc.perform(post("/api/predictions/placement-readiness")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(VALID_REQUEST_JSON))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.message").value("ML prediction service is currently unavailable"));
    }

    @Test
    void predictPlacementReadiness_whenMlReturnsInvalidResponse_returns502() throws Exception {
        String token = issueTokenForMockUser();
        when(mlPredictionService.predictPlacementReadiness(any()))
            .thenThrow(new MlInvalidResponseException("Invalid response from ML prediction service"));

        mockMvc.perform(post("/api/predictions/placement-readiness")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(VALID_REQUEST_JSON))
            .andExpect(status().isBadGateway())
            .andExpect(jsonPath("$.message").value("Invalid response from ML prediction service"));
    }

    @Test
    void healthEndpoints_returnExpectedStatuses() throws Exception {
        when(mlPredictionService.checkMlHealth())
            .thenReturn(new MlHealthResponse("UP", "CareerForge ML Service"))
            .thenReturn(new MlHealthResponse("DOWN", "CareerForge ML Service"));

        mockMvc.perform(get("/api/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.service").value("CareerForge Backend"));

        mockMvc.perform(get("/api/health/ml"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.service").value("CareerForge ML Service"));

        mockMvc.perform(get("/api/health/ml"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DOWN"))
            .andExpect(jsonPath("$.service").value("CareerForge ML Service"));
    }
}
