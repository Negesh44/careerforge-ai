package com.careerforge.backend.dto.dsa;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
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
public class DsaProblemRequest {

    @NotBlank(message = "problemName is required")
    private String problemName;

    @NotBlank(message = "topic is required")
    private String topic;

    @NotBlank(message = "difficulty is required")
    private String difficulty;

    @NotNull(message = "solved is required")
    private Boolean solved;

    @NotNull(message = "attempts is required")
    @Min(value = 1, message = "attempts must be at least 1")
    private Integer attempts;

    @NotNull(message = "timeTakenMinutes is required")
    @Min(value = 0, message = "timeTakenMinutes must be at least 0")
    private Double timeTakenMinutes;
}
