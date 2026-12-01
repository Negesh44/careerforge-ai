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
public class JobMatchRequest {

    @JsonProperty("profile_text")
    private String profileText;

    @JsonProperty("job_description")
    private String jobDescription;
}
