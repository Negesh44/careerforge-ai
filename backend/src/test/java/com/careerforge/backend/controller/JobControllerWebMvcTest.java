package com.careerforge.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerforge.backend.dto.job.JobMatchItemResponse;
import com.careerforge.backend.dto.job.JobMatchesResponse;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.exception.GlobalExceptionHandler;
import com.careerforge.backend.exception.MissingResumeForMatchingException;
import com.careerforge.backend.exception.MlServiceUnavailableException;
import com.careerforge.backend.repository.UserRepository;
import com.careerforge.backend.security.JwtAuthenticationFilter;
import com.careerforge.backend.security.JwtService;
import com.careerforge.backend.security.SecurityConfig;
import com.careerforge.backend.service.JobCatalogService;
import com.careerforge.backend.service.JobMatchingService;
import com.careerforge.backend.service.SkillDictionary;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(JobController.class)
@Import({
    SecurityConfig.class,
    JwtService.class,
    JwtAuthenticationFilter.class,
    GlobalExceptionHandler.class,
    JobCatalogService.class,
    SkillDictionary.class,
})
@TestPropertySource(properties = {
    "jwt.secret=test-jwt-secret-key-with-at-least-thirty-two-bytes",
    "jwt.expiration=86400000"
})
class JobControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private JobMatchingService jobMatchingService;

    @MockitoBean
    private UserRepository userRepository;

    private String issueTokenForUser(UUID userId) {
        User user = User.builder()
            .id(userId)
            .name("Negesh")
            .email("negesh@example.com")
            .passwordHash("hashed")
            .build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        return jwtService.generateToken(user);
    }

    @Test
    void listJobs_returnsPaginatedSampleCatalog() throws Exception {
        mockMvc.perform(get("/api/jobs?page=0&size=10"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(10))
            .andExpect(jsonPath("$.totalElements").value(54))
            .andExpect(jsonPath("$.content[0].sampleData").value(true));
    }

    @Test
    void getJobById_returnsJobDetailAnd404WhenMissing() throws Exception {
        mockMvc.perform(get("/api/jobs/10000000-0000-0000-0000-000000000001"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.title").value("Software Engineer (Entry Level)"))
            .andExpect(jsonPath("$.requiredSkills").isArray());

        mockMvc.perform(get("/api/jobs/" + UUID.randomUUID()))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Job not found"));
    }

    @Test
    void getJobMatches_withoutJwt_returns401() throws Exception {
        mockMvc.perform(get("/api/jobs/matches"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message").value("Unauthorized"));
    }

    @Test
    void getJobMatches_withJwt_returnsRankedMatches() throws Exception {
        UUID userId = UUID.randomUUID();
        String token = issueTokenForUser(userId);

        JobMatchesResponse matchesResponse = JobMatchesResponse.builder()
            .jobsAnalyzed(54)
            .bestMatchScore(87.0)
            .averageMatchScore(62.5)
            .formula("70% Semantic Similarity + 30% Explicit Skill Match")
            .matches(List.of(
                JobMatchItemResponse.builder()
                    .jobId(UUID.fromString("10000000-0000-0000-0000-000000000006"))
                    .title("Java Developer")
                    .company("ClearLedger Financial")
                    .location("Bengaluru")
                    .employmentType("Full-time")
                    .experienceRequired("1-3 years")
                    .description("Enterprise Java services")
                    .matchScore(87.0)
                    .semanticScore(91.0)
                    .skillScore(78.0)
                    .matchingSkills(List.of("Java", "Spring Boot", "PostgreSQL"))
                    .missingSkills(List.of("Git"))
                    .preferredSkillsMatched(List.of("Docker"))
                    .whyItMatches("Strong semantic alignment (91.0%)")
                    .recommendations(List.of("Build hands-on proficiency in Git"))
                    .sampleData(true)
                    .build()
            ))
            .build();

        when(jobMatchingService.getMatchesForUser(any(User.class), eq(10))).thenReturn(matchesResponse);

        mockMvc.perform(get("/api/jobs/matches")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.jobsAnalyzed").value(54))
            .andExpect(jsonPath("$.bestMatchScore").value(87.0))
            .andExpect(jsonPath("$.matches[0].title").value("Java Developer"))
            .andExpect(jsonPath("$.matches[0].matchingSkills[0]").value("Java"))
            .andExpect(jsonPath("$.matches[0].missingSkills[0]").value("Git"));
    }

    @Test
    void getJobMatches_withoutResume_returns400() throws Exception {
        String token = issueTokenForUser(UUID.randomUUID());
        when(jobMatchingService.getMatchesForUser(any(User.class), eq(10)))
            .thenThrow(new MissingResumeForMatchingException("Upload and analyze a resume before using job matching."));

        mockMvc.perform(get("/api/jobs/matches")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Upload and analyze a resume before using job matching."));
    }

    @Test
    void getJobMatches_whenMlUnavailable_returns503() throws Exception {
        String token = issueTokenForUser(UUID.randomUUID());
        when(jobMatchingService.getMatchesForUser(any(User.class), eq(10)))
            .thenThrow(new MlServiceUnavailableException("ML prediction service is currently unavailable"));

        mockMvc.perform(get("/api/jobs/matches")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.message").value("ML prediction service is currently unavailable"));
    }
}
