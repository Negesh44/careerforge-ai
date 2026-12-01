package com.careerforge.backend.dto.career;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CareerSourceDto {
    private String document;
    private String topic;
    private String category;
    private String source;
    private Double score;
}
