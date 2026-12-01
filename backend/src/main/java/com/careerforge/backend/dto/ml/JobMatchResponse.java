package com.careerforge.backend.dto.ml;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class JobMatchResponse {

    @JsonProperty("similarity_score")
    private Double similarityScore;

    @JsonProperty("match_percentage")
    private Double matchPercentage;
}
