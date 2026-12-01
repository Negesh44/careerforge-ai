package com.careerforge.backend.service;

import com.careerforge.backend.dto.dsa.DsaSummaryResponse;
import com.careerforge.backend.dto.job.JobPostingResponse;
import com.careerforge.backend.dto.ml.RagUserContext;
import com.careerforge.backend.entity.Prediction;
import com.careerforge.backend.entity.Resume;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.entity.UserSkill;
import com.careerforge.backend.repository.PredictionRepository;
import com.careerforge.backend.repository.ResumeRepository;
import com.careerforge.backend.repository.UserSkillRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Collects minimal, non-sensitive CareerForge analytics context strictly scoped
 * to the authenticated user for grounded RAG prompts.
 *
 * Never includes credentials, password hashes, email addresses, JWT secrets,
 * database details, or raw resume dumps.
 */
@Service
public class CareerContextService {

    public record ContextBundle(RagUserContext userContext, List<String> contextLabels) {
    }

    private final DsaService dsaService;
    private final ResumeService resumeService;
    private final ResumeRepository resumeRepository;
    private final UserSkillRepository userSkillRepository;
    private final PredictionRepository predictionRepository;
    private final JobCatalogService jobCatalogService;
    private final SkillDictionary skillDictionary;

    public CareerContextService(
        DsaService dsaService,
        ResumeService resumeService,
        ResumeRepository resumeRepository,
        UserSkillRepository userSkillRepository,
        PredictionRepository predictionRepository,
        JobCatalogService jobCatalogService,
        SkillDictionary skillDictionary
    ) {
        this.dsaService = dsaService;
        this.resumeService = resumeService;
        this.resumeRepository = resumeRepository;
        this.userSkillRepository = userSkillRepository;
        this.predictionRepository = predictionRepository;
        this.jobCatalogService = jobCatalogService;
        this.skillDictionary = skillDictionary;
    }

    @Transactional(readOnly = true)
    public ContextBundle buildRelevantContext(User authenticatedUser, String question) {
        String normalizedQ = question == null ? "" : question.toLowerCase(Locale.ROOT);
        boolean includeDsa = normalizedQ.isEmpty() || containsAny(
            normalizedQ,
            "dsa", "algorithm", "coding", "problem", "placement", "readiness", "interview", "improve", "prepare", "job", "role", "software", "ai", "ml"
        );
        boolean includeResumeAndSkills = normalizedQ.isEmpty() || containsAny(
            normalizedQ,
            "resume", "ats", "skill", "job", "apply", "role", "placement", "readiness", "improve", "ai", "ml", "software", "data", "cloud", "project"
        );
        boolean includePrediction = containsAny(
            normalizedQ,
            "placement", "readiness", "ready", "improve", "score", "chance", "prepare"
        );
        boolean includeJobs = containsAny(
            normalizedQ,
            "job", "role", "apply", "career", "software", "ai", "ml", "data", "cloud", "backend", "frontend", "match"
        );

        List<String> usedLabels = new ArrayList<>();

        Integer dsaScore = null;
        String dsaLevel = null;
        List<String> weakTopics = null;
        if (includeDsa) {
            DsaSummaryResponse dsaSummary = dsaService.getSummary(authenticatedUser);
            if (dsaSummary != null && dsaSummary.getTotalProblems() > 0) {
                dsaScore = dsaSummary.getDsaReadinessScore();
                dsaLevel = dsaSummary.getReadinessLevel();
                weakTopics = dsaSummary.getWeakTopics() != null && !dsaSummary.getWeakTopics().isEmpty()
                    ? dsaSummary.getWeakTopics()
                    : null;
                usedLabels.add("DSA Analytics");
            }
        }

        Double resumeAtsScore = null;
        List<String> skills = null;
        if (includeResumeAndSkills) {
            Set<String> mergedSkills = new LinkedHashSet<>();
            Optional<ResumeService.AnalyzedResumeSnapshot> snapshotOpt =
                resumeService.getLatestAnalyzedResume(authenticatedUser.getId());
            if (snapshotOpt.isPresent() && snapshotOpt.get().extractedSkills() != null) {
                mergedSkills.addAll(snapshotOpt.get().extractedSkills());
            }

            List<UserSkill> dbSkills = userSkillRepository.findByUserId(authenticatedUser.getId());
            if (dbSkills != null) {
                for (UserSkill us : dbSkills) {
                    if (us.getSkill() != null && us.getSkill().getName() != null) {
                        String normalized = skillDictionary.normalizeSkillName(us.getSkill().getName());
                        if (!normalized.isEmpty()) {
                            mergedSkills.add(normalized);
                        }
                    }
                }
            }
            if (!mergedSkills.isEmpty()) {
                skills = mergedSkills.stream().limit(25).toList();
                usedLabels.add("Verified Skills");
            }

            List<Resume> resumes = resumeRepository.findByUserIdOrderByCreatedAtDesc(authenticatedUser.getId());
            if (resumes != null && !resumes.isEmpty() && resumes.get(0).getResumeScore() != null) {
                resumeAtsScore = resumes.get(0).getResumeScore().doubleValue();
                usedLabels.add("Resume ATS");
            }
        }

        Double placementScore = null;
        String placementStatus = null;
        if (includePrediction) {
            List<Prediction> predictions =
                predictionRepository.findByUserIdOrderByCreatedAtDesc(authenticatedUser.getId());
            if (predictions != null && !predictions.isEmpty()) {
                Prediction latest = predictions.get(0);
                if (latest.getReadinessScore() != null) {
                    placementScore = latest.getReadinessScore().doubleValue();
                    placementStatus = classifyPlacementScore(placementScore);
                    usedLabels.add("Placement Prediction");
                }
            }
        }

        List<String> matchedRoles = null;
        if (includeJobs && skills != null && !skills.isEmpty()) {
            Set<String> skillSet = Set.copyOf(skills);
            matchedRoles = jobCatalogService.getAllJobs().stream()
                .map(job -> MapEntry.of(job, overlapCount(job, skillSet)))
                .filter(entry -> entry.score > 0)
                .sorted(Comparator.comparingInt((MapEntry entry) -> entry.score).reversed())
                .map(entry -> entry.job.getTitle())
                .distinct()
                .limit(5)
                .toList();
            if (!matchedRoles.isEmpty()) {
                usedLabels.add("Aligned Job Roles");
            } else {
                matchedRoles = null;
            }
        }

        boolean hasAnyContext = dsaScore != null
            || resumeAtsScore != null
            || (skills != null && !skills.isEmpty())
            || placementScore != null
            || (matchedRoles != null && !matchedRoles.isEmpty());

        if (!hasAnyContext) {
            return new ContextBundle(null, List.of());
        }

        RagUserContext context = RagUserContext.builder()
            .dsaReadinessScore(dsaScore)
            .dsaReadinessLevel(dsaLevel)
            .weakDsaTopics(weakTopics)
            .resumeAtsScore(resumeAtsScore)
            .skills(skills)
            .matchedJobRoles(matchedRoles)
            .placementReadinessScore(placementScore)
            .placementReadinessStatus(placementStatus)
            .build();

        return new ContextBundle(context, List.copyOf(usedLabels));
    }

    private int overlapCount(JobPostingResponse job, Set<String> userSkills) {
        int count = 0;
        if (job.getRequiredSkills() != null) {
            for (String skill : job.getRequiredSkills()) {
                if (userSkills.contains(skill)) {
                    count += 2;
                }
            }
        }
        if (job.getPreferredSkills() != null) {
            for (String skill : job.getPreferredSkills()) {
                if (userSkills.contains(skill)) {
                    count += 1;
                }
            }
        }
        return count;
    }

    private boolean containsAny(String haystack, String... needles) {
        for (String needle : needles) {
            if (haystack.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private String classifyPlacementScore(double score) {
        if (score >= 70.0) {
            return "PLACEMENT_READY";
        }
        if (score >= 50.0) {
            return "NEEDS_IMPROVEMENT";
        }
        return "NOT_READY";
    }

    private record MapEntry(JobPostingResponse job, int score) {
        private static MapEntry of(JobPostingResponse job, int score) {
            return new MapEntry(job, score);
        }
    }
}
