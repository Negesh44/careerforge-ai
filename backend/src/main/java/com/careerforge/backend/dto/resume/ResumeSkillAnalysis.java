package com.careerforge.backend.dto.resume;

import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeSkillAnalysis {
    private List<String> skills;
    private Map<String, List<String>> skillsByCategory;
    private List<String> softSkills;
    private int technicalSkillCount;
    private int softSkillCount;
    private double keywordDensity;
    private List<String> repeatedKeywords;
    private boolean excessiveRepetition;
}
