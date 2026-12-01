package com.careerforge.backend.dto.interview;

import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterviewAnswerResponse {
    private UUID interviewId;
    private String status;
    private int answeredQuestionNumber;
    private int totalQuestions;
    private boolean hasMoreQuestions;
    private AnswerEvaluationDto evaluation;
    private InterviewQuestionDto nextQuestion;
}
