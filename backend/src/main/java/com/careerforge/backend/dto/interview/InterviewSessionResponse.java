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
public class InterviewSessionResponse {
    private UUID interviewId;
    private String type;
    private String targetRole;
    private String status;
    private int currentQuestionNumber;
    private int totalQuestions;
    private InterviewQuestionDto currentQuestion;
    private List<InterviewQaItemDto> questions;
    private OffsetDateTime createdAt;
}
