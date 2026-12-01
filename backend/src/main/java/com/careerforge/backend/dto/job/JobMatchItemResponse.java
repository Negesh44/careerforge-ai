package com.careerforge.backend.dto.job;

import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobMatchItemResponse {
    private UUID jobId;
    private String title;
    private String company;
    private String location;
    private String employmentType;
    private String experienceRequired;
    private String description;
    private double matchScore;
    private double semanticScore;
    private double skillScore;
    private List<String> matchingSkills;
    private List<String> missingSkills;
    private List<String> preferredSkillsMatched;
    private String whyItMatches;
    private List<String> recommendations;
    private boolean sampleData;
}
