package com.careerforge.backend.service;

import com.careerforge.backend.dto.job.JobMatchItemResponse;
import com.careerforge.backend.dto.job.JobMatchesResponse;
import com.careerforge.backend.dto.job.JobPostingResponse;
import com.careerforge.backend.dto.ml.JobMatchResponse;
import com.careerforge.backend.entity.Resume;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.entity.UserSkill;
import com.careerforge.backend.exception.InvalidCredentialsException;
import com.careerforge.backend.exception.MissingResumeForMatchingException;
import com.careerforge.backend.repository.ResumeRepository;
import com.careerforge.backend.repository.UserSkillRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobMatchingService {

    public static final int DEFAULT_LIMIT = 10;
    public static final int MAX_LIMIT = 20;

    private static final Logger log = LoggerFactory.getLogger(JobMatchingService.class);

    private final JobCatalogService jobCatalogService;
    private final ResumeService resumeService;
    private final ResumeRepository resumeRepository;
    private final UserSkillRepository userSkillRepository;
    private final SkillDictionary skillDictionary;
    private final MlPredictionService mlPredictionService;
    private final double semanticWeight;
    private final double skillWeight;

    public JobMatchingService(
        JobCatalogService jobCatalogService,
        ResumeService resumeService,
        ResumeRepository resumeRepository,
        UserSkillRepository userSkillRepository,
        SkillDictionary skillDictionary,
        MlPredictionService mlPredictionService,
        @Value("${job.matching.semantic-weight:0.70}") double semanticWeight,
        @Value("${job.matching.skill-weight:0.30}") double skillWeight
    ) {
        this.jobCatalogService = jobCatalogService;
        this.resumeService = resumeService;
        this.resumeRepository = resumeRepository;
        this.userSkillRepository = userSkillRepository;
        this.skillDictionary = skillDictionary;
        this.mlPredictionService = mlPredictionService;
        this.semanticWeight = semanticWeight;
        this.skillWeight = skillWeight;
    }

    @Transactional(readOnly = true)
    public JobMatchesResponse getMatchesForUser(User authenticatedUser, int limit) {
        if (authenticatedUser == null || authenticatedUser.getId() == null) {
            throw new InvalidCredentialsException("Unauthorized");
        }

        int safeLimit = Math.min(MAX_LIMIT, Math.max(1, limit));

        Optional<ResumeService.AnalyzedResumeSnapshot> snapshotOpt =
            resumeService.getLatestAnalyzedResume(authenticatedUser.getId());

        List<UserSkill> userSkills = userSkillRepository.findByUserId(authenticatedUser.getId());
        List<String> profileSkillNames = buildNormalizedStudentSkills(snapshotOpt.orElse(null), userSkills);

        String profileText = buildProfileText(authenticatedUser, snapshotOpt.orElse(null), profileSkillNames);
        Set<String> studentSkillSet = new LinkedHashSet<>(profileSkillNames);

        List<JobPostingResponse> catalog = jobCatalogService.getAllJobs();
        log.info("Job matching started for user (catalogSize={})", catalog.size());

        List<JobMatchItemResponse> scoredJobs = new ArrayList<>(catalog.size());
        for (JobPostingResponse job : catalog) {
            String jobText = buildJobText(job);
            JobMatchResponse mlMatch = mlPredictionService.matchProfileToJob(profileText, jobText);

            double semanticScore = roundOneDecimal(mlMatch.getMatchPercentage());
            List<String> requiredSkills = job.getRequiredSkills();
            List<String> preferredSkills = job.getPreferredSkills();

            List<String> matchingSkills = requiredSkills.stream()
                .filter(studentSkillSet::contains)
                .toList();
            List<String> missingSkills = requiredSkills.stream()
                .filter(skill -> !studentSkillSet.contains(skill))
                .toList();
            List<String> preferredMatched = preferredSkills.stream()
                .filter(studentSkillSet::contains)
                .toList();

            double skillScore = requiredSkills.isEmpty()
                ? 100.0
                : roundOneDecimal((matchingSkills.size() * 100.0) / requiredSkills.size());

            double finalScore = roundOneDecimal((semanticScore * semanticWeight) + (skillScore * skillWeight));

            scoredJobs.add(JobMatchItemResponse.builder()
                .jobId(job.getId())
                .title(job.getTitle())
                .company(job.getCompany())
                .location(job.getLocation())
                .employmentType(job.getEmploymentType())
                .experienceRequired(job.getExperienceRequired())
                .description(job.getDescription())
                .matchScore(finalScore)
                .semanticScore(semanticScore)
                .skillScore(skillScore)
                .matchingSkills(matchingSkills)
                .missingSkills(missingSkills)
                .preferredSkillsMatched(preferredMatched)
                .whyItMatches(buildExplanation(semanticScore, matchingSkills, preferredMatched))
                .recommendations(buildRecommendations(job.getTitle(), missingSkills))
                .sampleData(job.isSampleData())
                .build());
        }

        scoredJobs.sort(
            Comparator.comparingDouble(JobMatchItemResponse::getMatchScore).reversed()
                .thenComparing(Comparator.comparingDouble(JobMatchItemResponse::getSemanticScore).reversed())
                .thenComparing(Comparator.comparingDouble(JobMatchItemResponse::getSkillScore).reversed())
        );

        double bestScore = scoredJobs.isEmpty() ? 0.0 : scoredJobs.get(0).getMatchScore();
        double avgScore = scoredJobs.isEmpty()
            ? 0.0
            : roundOneDecimal(scoredJobs.stream().mapToDouble(JobMatchItemResponse::getMatchScore).average().orElse(0.0));

        List<JobMatchItemResponse> topMatches = scoredJobs.size() > safeLimit
            ? scoredJobs.subList(0, safeLimit)
            : scoredJobs;

        String formula = String.format(
            Locale.ROOT,
            "%.0f%% Semantic Similarity + %.0f%% Explicit Skill Match",
            semanticWeight * 100,
            skillWeight * 100
        );

        log.info("Job matching completed (jobsAnalyzed={}, returned={}, bestScore={})",
            scoredJobs.size(), topMatches.size(), bestScore);

        return JobMatchesResponse.builder()
            .jobsAnalyzed(scoredJobs.size())
            .bestMatchScore(bestScore)
            .averageMatchScore(avgScore)
            .formula(formula)
            .matches(topMatches)
            .build();
    }

    private List<String> buildNormalizedStudentSkills(
        ResumeService.AnalyzedResumeSnapshot snapshot,
        List<UserSkill> userSkills
    ) {
        List<String> combined = new ArrayList<>();
        if (snapshot != null && snapshot.extractedSkills() != null) {
            combined.addAll(snapshot.extractedSkills());
        }
        if (userSkills != null) {
            for (UserSkill us : userSkills) {
                if (us.getSkill() != null && us.getSkill().getName() != null) {
                    combined.add(us.getSkill().getName());
                }
            }
        }
        return skillDictionary.normalizeSkills(combined);
    }

    private String buildProfileText(
        User user,
        ResumeService.AnalyzedResumeSnapshot snapshot,
        List<String> normalizedSkills
    ) {
        if (snapshot != null && snapshot.extractedText() != null && !snapshot.extractedText().isBlank()) {
            String baseText = snapshot.extractedText().trim();
            String lowerBase = baseText.toLowerCase(Locale.ROOT);
            List<String> extraSkills = normalizedSkills.stream()
                .filter(skill -> !lowerBase.contains(skill.toLowerCase(Locale.ROOT)))
                .toList();
            if (extraSkills.isEmpty()) {
                return baseText;
            }
            return baseText + "\nAdditional skills: " + String.join(", ", extraSkills);
        }

        List<Resume> persistedResumes = resumeRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        if (persistedResumes.isEmpty()) {
            throw new MissingResumeForMatchingException("Upload and analyze a resume before using job matching.");
        }

        if (normalizedSkills.isEmpty()) {
            throw new MissingResumeForMatchingException("Upload and analyze a resume before using job matching.");
        }

        return "Candidate resume: " + persistedResumes.get(0).getFileName()
            + "\nSkills: " + String.join(", ", normalizedSkills);
    }

    private String buildJobText(JobPostingResponse job) {
        return job.getTitle()
            + ". "
            + job.getDescription()
            + " Required skills: "
            + String.join(", ", job.getRequiredSkills());
    }

    private String buildExplanation(
        double semanticScore,
        List<String> matchingSkills,
        List<String> preferredMatched
    ) {
        String alignment = semanticScore >= 70.0
            ? "Strong semantic alignment"
            : (semanticScore >= 45.0 ? "Moderate semantic alignment" : "Exploratory semantic alignment");

        if (matchingSkills.isEmpty() && preferredMatched.isEmpty()) {
            return String.format(Locale.ROOT, "%s (%.1f%%) with the role description.", alignment, semanticScore);
        }

        List<String> highlights = new ArrayList<>(matchingSkills);
        for (String pref : preferredMatched) {
            if (!highlights.contains(pref)) {
                highlights.add(pref);
            }
        }
        List<String> topHighlights = highlights.size() > 4 ? highlights.subList(0, 4) : highlights;
        return String.format(
            Locale.ROOT,
            "%s (%.1f%%) backed by verified skills in %s.",
            alignment,
            semanticScore,
            String.join(", ", topHighlights)
        );
    }

    private List<String> buildRecommendations(String roleTitle, List<String> missingSkills) {
        if (missingSkills.isEmpty()) {
            return List.of("Tailor your resume bullets to highlight measurable impact for " + roleTitle + ".");
        }
        List<String> recs = new ArrayList<>();
        for (String skill : missingSkills.stream().limit(3).toList()) {
            recs.add("Build hands-on proficiency in " + skill + " and showcase it in a project.");
        }
        return recs;
    }

    private double roundOneDecimal(double value) {
        return Math.round(Math.max(0.0, Math.min(100.0, value)) * 10.0) / 10.0;
    }
}
