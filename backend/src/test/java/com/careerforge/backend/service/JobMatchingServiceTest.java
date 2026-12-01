package com.careerforge.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.careerforge.backend.dto.job.JobMatchesResponse;
import com.careerforge.backend.dto.ml.JobMatchResponse;
import com.careerforge.backend.entity.Skill;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.entity.UserSkill;
import com.careerforge.backend.exception.MissingResumeForMatchingException;
import com.careerforge.backend.exception.MlServiceUnavailableException;
import com.careerforge.backend.repository.ResumeRepository;
import com.careerforge.backend.repository.UserSkillRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
class JobMatchingServiceTest {

    @Mock
    private ResumeService resumeService;

    @Mock
    private ResumeRepository resumeRepository;

    @Mock
    private UserSkillRepository userSkillRepository;

    @Mock
    private MlPredictionService mlPredictionService;

    private JobCatalogService jobCatalogService;
    private SkillDictionary skillDictionary;
    private JobMatchingService jobMatchingService;

    @BeforeEach
    void setUp() {
        skillDictionary = new SkillDictionary();
        jobCatalogService = new JobCatalogService(new ObjectMapper(), skillDictionary);
        jobMatchingService = new JobMatchingService(
            jobCatalogService,
            resumeService,
            resumeRepository,
            userSkillRepository,
            skillDictionary,
            mlPredictionService,
            0.70,
            0.30
        );
    }

    @Test
    void getMatchesForUser_ranksJobsCombinesScoresAndNormalizesSkills() {
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).name("Alex").email("alex@example.com").build();

        ResumeService.AnalyzedResumeSnapshot snapshot = new ResumeService.AnalyzedResumeSnapshot(
            UUID.randomUUID(),
            "alex.pdf",
            "Experienced Java Spring Boot PostgreSQL React developer building REST APIs.",
            List.of("Java", "Spring Boot", "Postgres", "ReactJS"),
            OffsetDateTime.now()
        );
        when(resumeService.getLatestAnalyzedResume(userId)).thenReturn(Optional.of(snapshot));
        when(userSkillRepository.findByUserId(userId)).thenReturn(List.of(
            UserSkill.builder().skill(Skill.builder().name("Git").category("Cloud/DevOps").build()).proficiency("ADVANCED").build()
        ));

        when(mlPredictionService.matchProfileToJob(anyString(), anyString())).thenAnswer(invocation -> {
            String jobText = invocation.getArgument(1, String.class);
            if (jobText.contains("Java") && jobText.contains("Spring Boot")) {
                return new JobMatchResponse(0.88, 88.0);
            }
            return new JobMatchResponse(0.35, 35.0);
        });

        JobMatchesResponse response = jobMatchingService.getMatchesForUser(user, 5);

        assertThat(response.getJobsAnalyzed()).isGreaterThanOrEqualTo(50);
        assertThat(response.getMatches()).hasSize(5);
        assertThat(response.getMatches().get(0).getMatchScore()).isEqualTo(91.6);
        assertThat(response.getMatches().get(0).getMatchScore())
            .isGreaterThanOrEqualTo(response.getMatches().get(1).getMatchScore());
        assertThat(response.getMatches().get(0).getMatchingSkills())
            .contains("Java", "Spring Boot", "PostgreSQL", "Git");
        assertThat(response.getFormula()).isEqualTo("70% Semantic Similarity + 30% Explicit Skill Match");
    }

    @Test
    void getMatchesForUser_throwsMissingResumeExceptionWhenNoResumeAnalyzed() {
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).name("Alex").email("alex@example.com").build();
        when(resumeService.getLatestAnalyzedResume(userId)).thenReturn(Optional.empty());
        when(userSkillRepository.findByUserId(userId)).thenReturn(List.of());
        when(resumeRepository.findByUserIdOrderByCreatedAtDesc(userId)).thenReturn(List.of());

        assertThatThrownBy(() -> jobMatchingService.getMatchesForUser(user, 10))
            .isInstanceOf(MissingResumeForMatchingException.class)
            .hasMessage("Upload and analyze a resume before using job matching.");
    }

    @Test
    void getMatchesForUser_propagatesMlServiceUnavailable() {
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).name("Alex").email("alex@example.com").build();

        ResumeService.AnalyzedResumeSnapshot snapshot = new ResumeService.AnalyzedResumeSnapshot(
            UUID.randomUUID(),
            "alex.pdf",
            "Java Spring Boot engineer",
            List.of("Java", "Spring Boot"),
            OffsetDateTime.now()
        );
        when(resumeService.getLatestAnalyzedResume(userId)).thenReturn(Optional.of(snapshot));
        when(userSkillRepository.findByUserId(userId)).thenReturn(List.of());
        when(mlPredictionService.matchProfileToJob(anyString(), anyString()))
            .thenThrow(new MlServiceUnavailableException("ML prediction service is currently unavailable"));

        assertThatThrownBy(() -> jobMatchingService.getMatchesForUser(user, 10))
            .isInstanceOf(MlServiceUnavailableException.class);
    }
}
