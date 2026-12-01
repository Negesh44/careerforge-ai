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
public class AiFinalReportRequest {

    @JsonProperty("interview_type")
    private String interviewType;

    @JsonProperty("target_role")
    private String targetRole;

    @JsonProperty("qa_evaluations")
    private List<AiQaEvaluationInput> qaEvaluations;

    @JsonProperty("user_context")
    private RagUserContext userContext;
}
