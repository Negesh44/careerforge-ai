package com.careerforge.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerforge.backend.dto.ml.AiEvaluateResponse;
import com.careerforge.backend.dto.ml.AiFinalReportResponse;
import com.careerforge.backend.dto.ml.AiQuestionResponse;
import com.careerforge.backend.entity.Interview;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.exception.GlobalExceptionHandler;
import com.careerforge.backend.exception.MlServiceUnavailableException;
import com.careerforge.backend.repository.InterviewRepository;
import com.careerforge.backend.repository.UserRepository;
import com.careerforge.backend.security.JwtAuthenticationFilter;
import com.careerforge.backend.security.JwtService;
import com.careerforge.backend.security.SecurityConfig;
import com.careerforge.backend.service.CareerContextService;
import com.careerforge.backend.service.InterviewAiService;
import com.careerforge.backend.service.InterviewService;
import com.careerforge.backend.service.InterviewTaxonomy;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@WebMvcTest(InterviewController.class)
@Import({
    SecurityConfig.class,
    JwtService.class,
    JwtAuthenticationFilter.class,
    GlobalExceptionHandler.class,
    InterviewService.class,
    InterviewTaxonomy.class,
})
@TestPropertySource(properties = {
    "jwt.secret=test-jwt-secret-key-with-at-least-thirty-two-bytes",
    "jwt.expiration=86400000"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class InterviewControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private InterviewRepository interviewRepository;

    @MockitoBean
    private CareerContextService careerContextService;

    @MockitoBean
    private InterviewAiService interviewAiService;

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
    void interviewEndpoints_withoutJwt_return401() throws Exception {
        UUID someId = UUID.randomUUID();
        mockMvc.perform(post("/api/interviews/start")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"TECHNICAL\",\"targetRole\":\"Software Engineer\",\"questionCount\":3}"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/interviews/" + someId + "/answer")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"answer\":\"My response\"}"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/interviews/" + someId + "/finish")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/interviews")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/interviews/" + someId)).andExpect(status().isUnauthorized());
    }

    @Test
    void fullInterviewLifecycle_enforcesOwnershipAndCompletedProtection() throws Exception {
        UUID userA = UUID.randomUUID();
        UUID userB = UUID.randomUUID();
        String tokenA = issueToken(userA, "a@example.com");
        String tokenB = issueToken(userB, "b@example.com");

        AtomicReference<Interview> savedEntityRef = new AtomicReference<>();
        when(careerContextService.buildRelevantContext(any(), any()))
            .thenReturn(new CareerContextService.ContextBundle(null, List.of()));
        when(interviewRepository.save(any(Interview.class))).thenAnswer(inv -> {
            Interview entity = inv.getArgument(0);
            if (entity.getId() == null) {
                entity.setId(UUID.randomUUID());
            }
            savedEntityRef.set(entity);
            return entity;
        });

        when(interviewAiService.generateQuestion(any()))
            .thenReturn(
                AiQuestionResponse.builder()
                    .question("Explain Java OOP pillars.")
                    .difficulty("EASY")
                    .topic("OOP")
                    .expectedAreas(List.of("Encapsulation", "Polymorphism"))
                    .build(),
                AiQuestionResponse.builder()
                    .question("How do B-Tree indexes work in PostgreSQL?")
                    .difficulty("MEDIUM")
                    .topic("DBMS")
                    .expectedAreas(List.of("Balanced lookup", "Write trade-off"))
                    .build(),
                AiQuestionResponse.builder()
                    .question("How do you structure REST error responses?")
                    .difficulty("MEDIUM")
                    .topic("REST APIs")
                    .expectedAreas(List.of("Status codes"))
                    .build()
            );

        when(interviewAiService.evaluateAnswer(any()))
            .thenReturn(
                AiEvaluateResponse.builder()
                    .score(80)
                    .strengths(List.of("Clear polymorphism explanation"))
                    .weaknesses(List.of("Add concrete interface example"))
                    .feedback("Solid OOP answer.")
                    .improvement("Give an interface polymorphism example.")
                    .build()
            );

        when(interviewAiService.generateFinalReport(any()))
            .thenReturn(
                AiFinalReportResponse.builder()
                    .overallScore(80)
                    .strengths(List.of("Strong OOP foundations"))
                    .weaknesses(List.of("Add code-level examples"))
                    .recommendations(List.of("Practice designing interfaces"))
                    .build()
            );

        // Start 3-question interview as User A
        MvcResult startRes = mockMvc.perform(post("/api/interviews/start")
                .header("Authorization", "Bearer " + tokenA)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"TECHNICAL\",\"targetRole\":\"Java Developer\",\"questionCount\":3}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
            .andExpect(jsonPath("$.currentQuestionNumber").value(1))
            .andExpect(jsonPath("$.totalQuestions").value(3))
            .andExpect(jsonPath("$.currentQuestion.question").value("Explain Java OOP pillars."))
            .andReturn();

        JsonNode startJson = objectMapper.readTree(startRes.getResponse().getContentAsString());
        String interviewId = startJson.get("interviewId").asText();
        UUID uuid = UUID.fromString(interviewId);

        when(interviewRepository.findByIdAndUserId(uuid, userA)).thenAnswer(inv -> Optional.ofNullable(savedEntityRef.get()));
        when(interviewRepository.findByIdAndUserId(uuid, userB)).thenReturn(Optional.empty());
        when(interviewRepository.findByUserIdOrderByCreatedAtDesc(userA)).thenAnswer(inv -> List.of(savedEntityRef.get()));
        when(interviewRepository.findByUserIdOrderByCreatedAtDesc(userB)).thenReturn(List.of());

        // User B cannot submit answer or read User A's interview
        mockMvc.perform(post("/api/interviews/" + interviewId + "/answer")
                .header("Authorization", "Bearer " + tokenB)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"answer\":\"Hijack attempt\"}"))
            .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/interviews/" + interviewId)
                .header("Authorization", "Bearer " + tokenB))
            .andExpect(status().isNotFound());

        // User A submits Q1 answer -> receives evaluation + Q2
        mockMvc.perform(post("/api/interviews/" + interviewId + "/answer")
                .header("Authorization", "Bearer " + tokenA)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"answer\":\"Encapsulation, inheritance, abstraction, and polymorphism organize Java code cleanly.\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.evaluation.score").value(80))
            .andExpect(jsonPath("$.hasMoreQuestions").value(true))
            .andExpect(jsonPath("$.nextQuestion.questionNumber").value(2));

        // Finish interview -> calculates overall score, performance level, report
        mockMvc.perform(post("/api/interviews/" + interviewId + "/finish")
                .header("Authorization", "Bearer " + tokenA))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("COMPLETED"))
            .andExpect(jsonPath("$.overallScore").value(80))
            .andExpect(jsonPath("$.performanceLevel").value("VERY_GOOD"))
            .andExpect(jsonPath("$.recommendations[0]").value("Practice designing interfaces"));

        // Submitting answers after completion is rejected cleanly
        mockMvc.perform(post("/api/interviews/" + interviewId + "/answer")
                .header("Authorization", "Bearer " + tokenA)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"answer\":\"Late answer\"}"))
            .andExpect(status().isBadRequest());

        // History endpoints isolate User A vs User B
        mockMvc.perform(get("/api/interviews")
                .header("Authorization", "Bearer " + tokenA))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].overallScore").value(80));

        mockMvc.perform(get("/api/interviews")
                .header("Authorization", "Bearer " + tokenB))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void startAndAnswer_rejectInvalidInputsAndHandleAiUnavailable() throws Exception {
        String token = issueToken(UUID.randomUUID(), "a@example.com");

        // Invalid interview type
        mockMvc.perform(post("/api/interviews/start")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"INVALID\",\"targetRole\":\"Software Engineer\",\"questionCount\":5}"))
            .andExpect(status().isBadRequest());

        // Invalid role
        mockMvc.perform(post("/api/interviews/start")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"TECHNICAL\",\"targetRole\":\"Astronaut\",\"questionCount\":5}"))
            .andExpect(status().isBadRequest());

        // Out-of-bounds question count
        mockMvc.perform(post("/api/interviews/start")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"TECHNICAL\",\"targetRole\":\"Software Engineer\",\"questionCount\":25}"))
            .andExpect(status().isBadRequest());

        // AI service unavailable -> 503
        when(careerContextService.buildRelevantContext(any(), any()))
            .thenReturn(new CareerContextService.ContextBundle(null, List.of()));
        when(interviewAiService.generateQuestion(any()))
            .thenThrow(new MlServiceUnavailableException("AI interview service is currently unavailable"));

        mockMvc.perform(post("/api/interviews/start")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"HR\",\"targetRole\":\"Software Engineer\",\"questionCount\":5}"))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.message").value("AI interview service is currently unavailable"));
    }
}
