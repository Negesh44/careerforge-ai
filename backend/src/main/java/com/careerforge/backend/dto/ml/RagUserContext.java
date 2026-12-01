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
public class RagUserContext {

    @JsonProperty("dsa_readiness_score")
    private Integer dsaReadinessScore;

    @JsonProperty("dsa_readiness_level")
    private String dsaReadinessLevel;

    @JsonProperty("weak_dsa_topics")
    private List<String> weakDsaTopics;

    @JsonProperty("resume_ats_score")
    private Double resumeAtsScore;

    private List<String> skills;

    @JsonProperty("matched_job_roles")
    private List<String> matchedJobRoles;

    @JsonProperty("placement_readiness_status")
    private String placementReadinessStatus;

    @JsonProperty("placement_readiness_score")
    private Double placementReadinessScore;

    @JsonProperty("projects_summary")
    private String projectsSummary;
}
