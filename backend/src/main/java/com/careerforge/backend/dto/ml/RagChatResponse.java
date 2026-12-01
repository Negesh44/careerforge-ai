package com.careerforge.backend.dto.ml;

import com.careerforge.backend.dto.career.CareerSourceDto;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RagChatResponse {
    private String answer;
    private List<CareerSourceDto> sources;
}
