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
public class AnswerEvaluationDto {
    private int score;
    private List<String> strengths;
    private List<String> weaknesses;
    private String feedback;
    private String improvement;
}
