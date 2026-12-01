package com.careerforge.backend.dto.interview;

import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterviewHistoryItemDto {
    private UUID interviewId;
    private String type;
    private String targetRole;
    private String status;
    private Integer overallScore;
    private String performanceLevel;
    private int questionCount;
    private OffsetDateTime createdAt;
    private OffsetDateTime completedAt;
}
