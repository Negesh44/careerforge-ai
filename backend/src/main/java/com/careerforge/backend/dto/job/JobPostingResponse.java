package com.careerforge.backend.dto.job;

import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobPostingResponse {
    private UUID id;
    private String title;
    private String company;
    private String location;
    private String employmentType;
    private String experienceRequired;
    private String description;
    private List<String> requiredSkills;
    private List<String> preferredSkills;
    private boolean sampleData;
}
