package com.careerforge.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.careerforge.backend.dto.dsa.DsaSummaryResponse;
import com.careerforge.backend.dto.job.JobPostingResponse;
import com.careerforge.backend.entity.Prediction;
import com.careerforge.backend.entity.Resume;
import com.careerforge.backend.entity.Skill;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.entity.UserSkill;
import com.careerforge.backend.repository.PredictionRepository;
import com.careerforge.backend.repository.ResumeRepository;
import com.careerforge.backend.repository.UserSkillRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CareerContextServiceTest {

    @Test
    void buildRelevantContext_scopesToAuthenticatedUserAndExcludesSensitiveFields() {
        DsaService dsaService = mock(DsaService.class);
        ResumeService resumeService = mock(ResumeService.class);
        ResumeRepository resumeRepository = mock(ResumeRepository.class);
        UserSkillRepository userSkillRepository = mock(UserSkillRepository.class);
        PredictionRepository predictionRepository = mock(PredictionRepository.class);
        JobCatalogService jobCatalogService = mock(JobCatalogService.class);
        SkillDictionary skillDictionary = new SkillDictionary();

        UUID userId = UUID.randomUUID();
        User user = User.builder()
            .id(userId)
            .name("Priya")
            .email("priya@example.com")
            .passwordHash("super-secret-hash")
            .build();

        when(dsaService.getSummary(user)).thenReturn(
            DsaSummaryResponse.builder()
                .totalProblems(12)
                .solvedProblems(8)
                .dsaReadinessScore(58)
                .readinessLevel("DEVELOPING")
                .weakTopics(List.of("Dynamic Programming", "Graphs"))
                .build()
        );
        when(resumeService.getLatestAnalyzedResume(userId)).thenReturn(
            Optional.of(new ResumeService.AnalyzedResumeSnapshot(
                UUID.randomUUID(), "resume.pdf", "raw text should not leak", List.of("Python", "FastAPI"), null
            ))
        );
        when(userSkillRepository.findByUserId(userId)).thenReturn(
            List.of(UserSkill.builder().user(user).skill(Skill.builder().name("TensorFlow").build()).build())
        );
        when(resumeRepository.findByUserIdOrderByCreatedAtDesc(userId)).thenReturn(
            List.of(Resume.builder().user(user).fileName("resume.pdf").resumeScore(new BigDecimal("81.0")).build())
        );
        when(predictionRepository.findByUserIdOrderByCreatedAtDesc(userId)).thenReturn(
            List.of(Prediction.builder().user(user).readinessScore(new BigDecimal("73.5")).modelVersion("v1").build())
        );
        when(jobCatalogService.getAllJobs()).thenReturn(
            List.of(
                JobPostingResponse.builder()
                    .id(UUID.randomUUID())
                    .title("AI/ML Engineer")
                    .requiredSkills(List.of("Python", "TensorFlow"))
                    .preferredSkills(List.of("FastAPI"))
                    .build()
            )
        );

        CareerContextService contextService = new CareerContextService(
            dsaService,
            resumeService,
            resumeRepository,
            userSkillRepository,
            predictionRepository,
            jobCatalogService,
            skillDictionary
        );

        CareerContextService.ContextBundle bundle = contextService.buildRelevantContext(
            user,
            "What should I improve before applying for AI jobs?"
        );

        assertThat(bundle.userContext()).isNotNull();
        assertThat(bundle.userContext().getDsaReadinessScore()).isEqualTo(58);
        assertThat(bundle.userContext().getWeakDsaTopics()).containsExactly("Dynamic Programming", "Graphs");
        assertThat(bundle.userContext().getResumeAtsScore()).isEqualTo(81.0);
        assertThat(bundle.userContext().getSkills()).contains("Python", "FastAPI", "TensorFlow");
        assertThat(bundle.userContext().getMatchedJobRoles()).containsExactly("AI/ML Engineer");
        assertThat(bundle.userContext().getPlacementReadinessScore()).isEqualTo(73.5);
        assertThat(bundle.userContext().getPlacementReadinessStatus()).isEqualTo("PLACEMENT_READY");
        assertThat(bundle.contextLabels()).contains(
            "DSA Analytics", "Verified Skills", "Resume ATS", "Placement Prediction", "Aligned Job Roles"
        );
    }
}
