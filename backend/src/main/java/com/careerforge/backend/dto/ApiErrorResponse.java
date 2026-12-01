package com.careerforge.backend.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public class ApiErrorResponse {
    private String message;
    private Map<String, String> errors;

    public ApiErrorResponse(String message) {
        this(message, null);
    }
}
