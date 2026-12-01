package com.careerforge.backend.dto.resume;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeMetrics {
    private int wordCount;
    private int technicalSkillCount;
    private int softSkillCount;
    private int quantifiedBulletCount;
    private int strongActionVerbCount;
    private double keywordDensity;
}
