package com.careerforge.backend.dto.resume;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeContactAnalysis {
    private boolean emailPresent;
    private boolean phonePresent;
    private boolean linkedinPresent;
    private boolean githubPresent;
    private boolean portfolioPresent;
}
