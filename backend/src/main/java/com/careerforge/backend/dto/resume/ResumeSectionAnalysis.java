package com.careerforge.backend.dto.resume;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeSectionAnalysis {
    private boolean contact;
    private boolean summary;
    private boolean education;
    private boolean skills;
    private boolean experience;
    private boolean internship;
    private boolean projects;
    private boolean certifications;
    private boolean achievements;
    private boolean languages;
    private boolean links;
}
