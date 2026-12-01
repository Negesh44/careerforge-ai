package com.careerforge.backend.dto.career;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CareerChatResponse {
    private String answer;
    private List<CareerSourceDto> sources;
    private boolean grounded;
    private List<String> userContextUsed;
}
