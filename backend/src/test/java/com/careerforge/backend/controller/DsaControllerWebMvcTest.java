package com.careerforge.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerforge.backend.entity.DsaProgress;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.exception.GlobalExceptionHandler;
import com.careerforge.backend.repository.DsaProgressRepository;
import com.careerforge.backend.repository.UserRepository;
import com.careerforge.backend.security.JwtAuthenticationFilter;
import com.careerforge.backend.security.JwtService;
import com.careerforge.backend.security.SecurityConfig;
import com.careerforge.backend.service.DsaAnalyticsService;
import com.careerforge.backend.service.DsaRecommendationService;
import com.careerforge.backend.service.DsaService;
import com.careerforge.backend.service.DsaTaxonomy;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DsaController.class)
@Import({
    SecurityConfig.class,
    JwtService.class,
    JwtAuthenticationFilter.class,
    GlobalExceptionHandler.class,
    DsaService.class,
    DsaTaxonomy.class,
    DsaAnalyticsService.class,
    DsaRecommendationService.class,
})
@TestPropertySource(properties = {
    "jwt.secret=test-jwt-secret-key-with-at-least-thirty-two-bytes",
    "jwt.expiration=86400000"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class DsaControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private DsaProgressRepository dsaProgressRepository;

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
    void dsaEndpoints_withoutJwt_return401() throws Exception {
        mockMvc.perform(get("/api/dsa/summary")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/dsa/problems")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/dsa/topics")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/dsa/recommendations")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/dsa/trends")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/dsa/problems")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"problemName\":\"Two Sum\",\"topic\":\"Arrays\",\"difficulty\":\"EASY\",\"solved\":true,\"attempts\":1,\"timeTakenMinutes\":15}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void addProblemAndQueryAnalytics_enforcesOwnershipAndNormalizesInput() throws Exception {
        UUID userA = UUID.randomUUID();
        UUID userB = UUID.randomUUID();
        String tokenA = issueToken(userA, "a@example.com");
        String tokenB = issueToken(userB, "b@example.com");

        when(dsaProgressRepository.findByUserIdAndTopic(eq(userA), any())).thenReturn(Optional.empty());
        when(dsaProgressRepository.save(any(DsaProgress.class))).thenAnswer(inv -> inv.getArgument(0));
        when(dsaProgressRepository.findByUserId(userB)).thenReturn(List.of());

        mockMvc.perform(post("/api/dsa/problems")
                .header("Authorization", "Bearer " + tokenA)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"problemName\":\"Climbing Stairs\",\"topic\":\"DP\",\"difficulty\":\"easy\",\"solved\":true,\"attempts\":1,\"timeTakenMinutes\":14}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.topic").value("Dynamic Programming"))
            .andExpect(jsonPath("$.difficulty").value("EASY"))
            .andExpect(jsonPath("$.solved").value(true));

        mockMvc.perform(post("/api/dsa/problems")
                .header("Authorization", "Bearer " + tokenA)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"problemName\":\"Course Schedule\",\"topic\":\"Graphs\",\"difficulty\":\"MEDIUM\",\"solved\":false,\"attempts\":3,\"timeTakenMinutes\":45}"))
            .andExpect(status().isCreated());

        // Filtered query for User A
        mockMvc.perform(get("/api/dsa/problems?topic=DP&solved=true")
                .header("Authorization", "Bearer " + tokenA))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].problemName").value("Climbing Stairs"));

        // User B cannot see User A's DSA records
        mockMvc.perform(get("/api/dsa/problems")
                .header("Authorization", "Bearer " + tokenB))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));

        // Analytics endpoints for User A
        mockMvc.perform(get("/api/dsa/summary")
                .header("Authorization", "Bearer " + tokenA))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalProblems").value(2))
            .andExpect(jsonPath("$.solvedProblems").value(1))
            .andExpect(jsonPath("$.unsolvedProblems").value(1))
            .andExpect(jsonPath("$.easySolved").value(1))
            .andExpect(jsonPath("$.solveRate").value(50.0));

        mockMvc.perform(get("/api/dsa/topics")
                .header("Authorization", "Bearer " + tokenA))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].status").value("INSUFFICIENT_DATA"));

        mockMvc.perform(get("/api/dsa/recommendations")
                .header("Authorization", "Bearer " + tokenA))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].topic").exists())
            .andExpect(jsonPath("$[0].priority").exists());

        mockMvc.perform(get("/api/dsa/trends")
                .header("Authorization", "Bearer " + tokenA))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].problemsAttempted").value(2))
            .andExpect(jsonPath("$[0].problemsSolved").value(1));
    }

    @Test
    void addProblem_rejectsInvalidFields() throws Exception {
        String token = issueToken(UUID.randomUUID(), "a@example.com");

        // Invalid topic
        mockMvc.perform(post("/api/dsa/problems")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"problemName\":\"X\",\"topic\":\"InvalidTopic\",\"difficulty\":\"EASY\",\"solved\":true,\"attempts\":1,\"timeTakenMinutes\":10}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Unsupported DSA topic: InvalidTopic"));

        // Invalid attempts & negative time
        mockMvc.perform(post("/api/dsa/problems")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"problemName\":\"\",\"topic\":\"Arrays\",\"difficulty\":\"EASY\",\"solved\":true,\"attempts\":0,\"timeTakenMinutes\":-5}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Validation failed"));
    }
}
