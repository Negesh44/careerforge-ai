package com.careerforge.backend.dto.interview;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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
public class StartInterviewRequest {

    @NotBlank(message = "Interview type is required")
    @Size(max = 30, message = "Interview type must not exceed 30 characters")
    private String type;

    @NotBlank(message = "Target role is required")
    @Size(max = 80, message = "Target role must not exceed 80 characters")
    private String targetRole;

    @Min(value = 3, message = "Question count must be between 3 and 10")
    @Max(value = 10, message = "Question count must be between 3 and 10")
    private Integer questionCount;
}
