package com.careerforge.backend.dto.job;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobMatchesResponse {
    private int jobsAnalyzed;
    private double bestMatchScore;
    private double averageMatchScore;
    private String formula;
    private List<JobMatchItemResponse> matches;
}
