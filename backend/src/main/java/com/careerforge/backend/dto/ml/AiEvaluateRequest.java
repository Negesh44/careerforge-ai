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
public class AiEvaluateRequest {

    @JsonProperty("interview_type")
    private String interviewType;

    @JsonProperty("target_role")
    private String targetRole;

    private String question;
    private String answer;
    private String topic;

    @JsonProperty("expected_areas")
    private List<String> expectedAreas;

    @JsonProperty("user_context")
    private RagUserContext userContext;
}
