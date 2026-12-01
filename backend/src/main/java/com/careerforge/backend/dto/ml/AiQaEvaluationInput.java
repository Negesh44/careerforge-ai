package com.careerforge.backend.dto.ml;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiQaEvaluationInput {
    private String question;
    private String topic;
    private int score;
    private List<String> strengths;
    private List<String> weaknesses;
}
