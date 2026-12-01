package com.careerforge.backend.dto.interview;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterviewQaItemDto {
    private int questionNumber;
    private String question;
    private String difficulty;
    private String topic;
    private List<String> expectedAreas;
    private String answer;
    private AnswerEvaluationDto evaluation;
}
