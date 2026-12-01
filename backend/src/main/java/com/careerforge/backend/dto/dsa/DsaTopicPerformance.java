package com.careerforge.backend.dto.dsa;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DsaTopicPerformance {
    private String topic;
    private int attempted;
    private int solved;
    private double solveRate;
    private double averageTimeMinutes;
    private int weaknessScore;
    private String classification;
}
