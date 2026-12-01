package com.careerforge.backend.dto.resume;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeScoreBreakdown {
    private String scoreLabel;
    private int contactAndHeader;
    private int structureAndSections;
    private int skillsRelevance;
    private int experienceAndProjects;
    private int education;
    private int keywords;
    private int formattingAndReadability;
    private int linksCompleteness;
}
