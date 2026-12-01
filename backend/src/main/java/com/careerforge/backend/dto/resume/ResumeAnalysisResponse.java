package com.careerforge.backend.dto.resume;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeAnalysisResponse {
    private UUID resumeId;
    private String fileName;
    private int pageCount;
    private int atsScore;
    private String scoreLabel;
    private ResumeSectionAnalysis sections;
    private ResumeContactAnalysis contact;
    private List<String> skills;
    private ResumeSkillAnalysis skillAnalysis;
    private ResumeScoreBreakdown scoreBreakdown;
    private ResumeMetrics metrics;
    private List<String> issues;
    private List<String> recommendations;
    private OffsetDateTime createdAt;
}
