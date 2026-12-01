package com.careerforge.backend.dto.dsa;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DsaSummaryResponse {
    private int totalProblems;
    private int solvedProblems;
    private int unsolvedProblems;
    private int easySolved;
    private int mediumSolved;
    private int hardSolved;
    private double solveRate;
    private double averageTimeMinutes;
    private int currentStreakDays;
    private int dsaReadinessScore;
    private String readinessLevel;
    private String readinessExplanation;
    private List<String> weakTopics;
}
