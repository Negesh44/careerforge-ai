package com.careerforge.backend.dto.interview;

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
public class InterviewReportResponse {
    private UUID interviewId;
    private String type;
    private String targetRole;
    private String status;
    private int questionCount;
    private int overallScore;
    private String performanceLevel;
    private List<String> strengths;
    private List<String> weaknesses;
    private List<String> recommendations;
    private List<InterviewQaItemDto> questions;
    private OffsetDateTime createdAt;
    private OffsetDateTime completedAt;
}
