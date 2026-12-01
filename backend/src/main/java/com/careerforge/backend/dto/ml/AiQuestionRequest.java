package com.careerforge.backend.dto.ml;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiQuestionRequest {

    @JsonProperty("interview_type")
    private String interviewType;

    @JsonProperty("target_role")
    private String targetRole;

    @JsonProperty("question_number")
    private int questionNumber;

    @JsonProperty("total_questions")
    private int totalQuestions;

    @JsonProperty("previous_questions")
    private List<String> previousQuestions;

    @JsonProperty("previous_answers")
    private List<String> previousAnswers;

    @JsonProperty("user_context")
    private RagUserContext userContext;
}
