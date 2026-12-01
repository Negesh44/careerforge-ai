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
public class AiQuestionResponse {
    private String question;
    private String difficulty;
    private String topic;
    private List<String> expectedAreas;
}
