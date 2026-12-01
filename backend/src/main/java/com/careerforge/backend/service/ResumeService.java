package com.careerforge.backend.service;

import com.careerforge.backend.dto.MessageResponse;
import com.careerforge.backend.dto.resume.ResumeAnalysisResponse;
import com.careerforge.backend.dto.resume.ResumeSummaryResponse;
import com.careerforge.backend.entity.Resume;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.exception.InvalidCredentialsException;
import com.careerforge.backend.exception.ResourceNotFoundException;
import com.careerforge.backend.repository.ResumeRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Coordinates PDF resume upload, parsing, ATS/NLP analysis, and ownership-scoped persistence.
 *
 * Persistence note: the existing Step 2 `resumes` table stores
 * (id, user_id, file_name, file_url, resume_score, created_at, updated_at).
 * Detailed analysis fields (sections, contact flags, extracted skills, metrics,
 * issues, recommendations) and extracted text are not persisted to the DB because
 * the existing schema does not include columns for them yet; the latest analyzed
 * snapshot per user is kept in memory for downstream job matching without exposing
 * raw resume text over HTTP.
 */
@Service
public class ResumeService {

    public record AnalyzedResumeSnapshot(
        UUID resumeId,
        String fileName,
        String extractedText,
        List<String> extractedSkills,
        OffsetDateTime analyzedAt
    ) {
    }

    private final ResumeParserService resumeParserService;
    private final ResumeAnalyzerService resumeAnalyzerService;
    private final ResumeRepository resumeRepository;
    private final Map<UUID, AnalyzedResumeSnapshot> latestAnalyzedByUser = new ConcurrentHashMap<>();

    public ResumeService(
        ResumeParserService resumeParserService,
        ResumeAnalyzerService resumeAnalyzerService,
        ResumeRepository resumeRepository
    ) {
        this.resumeParserService = resumeParserService;
        this.resumeAnalyzerService = resumeAnalyzerService;
        this.resumeRepository = resumeRepository;
    }

    @Transactional
    public ResumeAnalysisResponse uploadAndAnalyze(User authenticatedUser, MultipartFile file) {
        requireUser(authenticatedUser);

        ResumeParserService.ParsedResume parsed = resumeParserService.parsePdf(file);
        ResumeAnalysisResponse analysis = resumeAnalyzerService.analyze(parsed);

        String internalRef = "internal://resumes/" + authenticatedUser.getId() + "/" + UUID.randomUUID();
        Resume resumeEntity = Resume.builder()
            .user(authenticatedUser)
            .fileName(parsed.fileName())
            .fileUrl(internalRef)
            .resumeScore(BigDecimal.valueOf(analysis.getAtsScore()))
            .build();

        Resume saved = resumeRepository.save(resumeEntity);

        latestAnalyzedByUser.put(
            authenticatedUser.getId(),
            new AnalyzedResumeSnapshot(
                saved.getId(),
                parsed.fileName(),
                parsed.extractedText(),
                List.copyOf(analysis.getSkills()),
                saved.getCreatedAt() != null ? saved.getCreatedAt() : OffsetDateTime.now()
            )
        );

        return ResumeAnalysisResponse.builder()
            .resumeId(saved.getId())
            .fileName(analysis.getFileName())
            .pageCount(analysis.getPageCount())
            .atsScore(analysis.getAtsScore())
            .scoreLabel(analysis.getScoreLabel())
            .sections(analysis.getSections())
            .contact(analysis.getContact())
            .skills(analysis.getSkills())
            .skillAnalysis(analysis.getSkillAnalysis())
            .scoreBreakdown(analysis.getScoreBreakdown())
            .metrics(analysis.getMetrics())
            .issues(analysis.getIssues())
            .recommendations(analysis.getRecommendations())
            .createdAt(saved.getCreatedAt())
            .build();
    }

    @Transactional(readOnly = true)
    public List<ResumeSummaryResponse> listResumes(User authenticatedUser) {
        requireUser(authenticatedUser);
        return resumeRepository.findByUserIdOrderByCreatedAtDesc(authenticatedUser.getId())
            .stream()
            .map(this::toSummaryResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public ResumeSummaryResponse getResume(User authenticatedUser, UUID resumeId) {
        requireUser(authenticatedUser);
        Resume resume = resumeRepository.findByIdAndUserId(resumeId, authenticatedUser.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Resume not found"));
        return toSummaryResponse(resume);
    }

    @Transactional
    public MessageResponse deleteResume(User authenticatedUser, UUID resumeId) {
        requireUser(authenticatedUser);
        Resume resume = resumeRepository.findByIdAndUserId(resumeId, authenticatedUser.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Resume not found"));
        resumeRepository.delete(resume);
        AnalyzedResumeSnapshot cached = latestAnalyzedByUser.get(authenticatedUser.getId());
        if (cached != null && resumeId.equals(cached.resumeId())) {
            latestAnalyzedByUser.remove(authenticatedUser.getId());
        }
        return new MessageResponse("Resume deleted successfully");
    }

    public Optional<AnalyzedResumeSnapshot> getLatestAnalyzedResume(UUID userId) {
        if (userId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(latestAnalyzedByUser.get(userId));
    }

    private void requireUser(User user) {
        if (user == null || user.getId() == null) {
            throw new InvalidCredentialsException("Unauthorized");
        }
    }

    private ResumeSummaryResponse toSummaryResponse(Resume resume) {
        return ResumeSummaryResponse.builder()
            .id(resume.getId())
            .fileName(resume.getFileName())
            .atsScore(resume.getResumeScore())
            .scoreLabel(ResumeAnalyzerService.SCORE_LABEL)
            .createdAt(resume.getCreatedAt())
            .updatedAt(resume.getUpdatedAt())
            .build();
    }
}
