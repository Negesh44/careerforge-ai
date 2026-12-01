package com.careerforge.backend.dto.ml;

import com.careerforge.backend.dto.career.ChatMessageDto;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RagChatRequest {

    private String message;

    @JsonProperty("top_k")
    private Integer topK;

    private List<ChatMessageDto> history;

    @JsonProperty("user_context")
    private RagUserContext userContext;
}
