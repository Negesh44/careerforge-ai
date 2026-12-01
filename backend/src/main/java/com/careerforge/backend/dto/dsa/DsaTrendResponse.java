package com.careerforge.backend.dto.dsa;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DsaTrendResponse {
    private String week;
    private int problemsAttempted;
    private int problemsSolved;
    private int easySolved;
    private int mediumSolved;
    private int hardSolved;
    private double averageTimeMinutes;
}
