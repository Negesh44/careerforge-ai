package com.careerforge.backend.dto.dsa;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DsaRecommendation {
    private String priority;
    private String topic;
    private String difficulty;
    private String reason;
    private int recommendedCount;
    private String advice;
}
