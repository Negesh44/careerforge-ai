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
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Coordinates PDF resume upload, parsing, ATS/NLP analysis, and ownership-scoped persistence.
 *
 * Persistence note: the existing Step 2 `resumes` table stores
 * (id, user_id, file_name, file_url, resume_score, created_at, updated_at).
 * Detailed analysis fields (sections, contact flags, extracted skills, metrics,
 * issues, recommendations) and extracted text are not persisted because the existing
 * schema does not include columns for them yet.
 */
@Service
public class ResumeService {

    private final ResumeParserService resumeParserService;
    private final ResumeAnalyzerService resumeAnalyzerService;
    private final ResumeRepository resumeRepository;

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
        return new MessageResponse("Resume deleted successfully");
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
