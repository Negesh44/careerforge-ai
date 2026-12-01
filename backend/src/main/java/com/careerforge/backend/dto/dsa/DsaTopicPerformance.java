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
    private int totalProblems;
    private int attempted;
    private int solved;
    private double solveRate;
    private double averageTimeMinutes;
    private double averageAttempts;
    private int weaknessScore;
    private String status;
    private String classification;
    private String weaknessReason;
    private String recommendedDifficulty;
}
