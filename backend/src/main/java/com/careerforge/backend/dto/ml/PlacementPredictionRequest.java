package com.careerforge.backend.dto.ml;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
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
public class PlacementPredictionRequest {

    @NotNull(message = "cgpa is required")
    @DecimalMin(value = "0.0", message = "cgpa must be at least 0")
    @DecimalMax(value = "10.0", message = "cgpa must be at most 10")
    private Double cgpa;

    @NotNull(message = "attendance_percentage is required")
    @DecimalMin(value = "0.0", message = "attendance_percentage must be at least 0")
    @DecimalMax(value = "100.0", message = "attendance_percentage must be at most 100")
    @JsonProperty("attendance_percentage")
    private Double attendancePercentage;

    @NotNull(message = "backlogs is required")
    @Min(value = 0, message = "backlogs must be at least 0")
    private Integer backlogs;

    @NotNull(message = "dsa_problems_solved is required")
    @Min(value = 0, message = "dsa_problems_solved must be at least 0")
    @JsonProperty("dsa_problems_solved")
    private Integer dsaProblemsSolved;

    @NotNull(message = "dsa_easy_solved is required")
    @Min(value = 0, message = "dsa_easy_solved must be at least 0")
    @JsonProperty("dsa_easy_solved")
    private Integer dsaEasySolved;

    @NotNull(message = "dsa_medium_solved is required")
    @Min(value = 0, message = "dsa_medium_solved must be at least 0")
    @JsonProperty("dsa_medium_solved")
    private Integer dsaMediumSolved;

    @NotNull(message = "dsa_hard_solved is required")
    @Min(value = 0, message = "dsa_hard_solved must be at least 0")
    @JsonProperty("dsa_hard_solved")
    private Integer dsaHardSolved;

    @NotNull(message = "dsa_contest_rating is required")
    @Min(value = 0, message = "dsa_contest_rating must be at least 0")
    @JsonProperty("dsa_contest_rating")
    private Integer dsaContestRating;

    @NotNull(message = "projects_count is required")
    @Min(value = 0, message = "projects_count must be at least 0")
    @JsonProperty("projects_count")
    private Integer projectsCount;

    @NotNull(message = "major_projects_count is required")
    @Min(value = 0, message = "major_projects_count must be at least 0")
    @JsonProperty("major_projects_count")
    private Integer majorProjectsCount;

    @NotNull(message = "github_repositories is required")
    @Min(value = 0, message = "github_repositories must be at least 0")
    @JsonProperty("github_repositories")
    private Integer githubRepositories;

    @NotNull(message = "github_contributions is required")
    @Min(value = 0, message = "github_contributions must be at least 0")
    @JsonProperty("github_contributions")
    private Integer githubContributions;

    @NotNull(message = "mock_interviews is required")
    @Min(value = 0, message = "mock_interviews must be at least 0")
    @JsonProperty("mock_interviews")
    private Integer mockInterviews;

    @NotNull(message = "average_interview_score is required")
    @DecimalMin(value = "0.0", message = "average_interview_score must be at least 0")
    @DecimalMax(value = "100.0", message = "average_interview_score must be at most 100")
    @JsonProperty("average_interview_score")
    private Double averageInterviewScore;

    @NotNull(message = "aptitude_tests_taken is required")
    @Min(value = 0, message = "aptitude_tests_taken must be at least 0")
    @JsonProperty("aptitude_tests_taken")
    private Integer aptitudeTestsTaken;

    @NotNull(message = "aptitude_average_score is required")
    @DecimalMin(value = "0.0", message = "aptitude_average_score must be at least 0")
    @DecimalMax(value = "100.0", message = "aptitude_average_score must be at most 100")
    @JsonProperty("aptitude_average_score")
    private Double aptitudeAverageScore;

    @NotNull(message = "resume_ats_score is required")
    @DecimalMin(value = "0.0", message = "resume_ats_score must be at least 0")
    @DecimalMax(value = "100.0", message = "resume_ats_score must be at most 100")
    @JsonProperty("resume_ats_score")
    private Double resumeAtsScore;

    @NotNull(message = "technical_skills_count is required")
    @Min(value = 0, message = "technical_skills_count must be at least 0")
    @JsonProperty("technical_skills_count")
    private Integer technicalSkillsCount;

    @NotNull(message = "certifications_count is required")
    @Min(value = 0, message = "certifications_count must be at least 0")
    @JsonProperty("certifications_count")
    private Integer certificationsCount;

    @NotNull(message = "internships_count is required")
    @Min(value = 0, message = "internships_count must be at least 0")
    @JsonProperty("internships_count")
    private Integer internshipsCount;

    @NotNull(message = "communication_score is required")
    @DecimalMin(value = "0.0", message = "communication_score must be at least 0")
    @DecimalMax(value = "100.0", message = "communication_score must be at most 100")
    @JsonProperty("communication_score")
    private Double communicationScore;
}
