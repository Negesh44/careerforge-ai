package com.careerforge.backend.dto.career;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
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
public class CareerChatRequest {

    @NotBlank(message = "Question message is required")
    @Size(max = 2000, message = "Question message must not exceed 2000 characters")
    private String message;

    @Valid
    @Size(max = 10, message = "Conversation history must not exceed 10 turns")
    private List<ChatMessageDto> history;

    @Min(value = 1, message = "topK must be at least 1")
    @Max(value = 10, message = "topK must not exceed 10")
    private Integer topK;
}
