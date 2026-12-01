package com.careerforge.backend.controller;

import com.careerforge.backend.dto.career.CareerChatRequest;
import com.careerforge.backend.dto.career.CareerChatResponse;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.exception.InvalidCredentialsException;
import com.careerforge.backend.service.CareerAssistantService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/career")
public class CareerAssistantController {

    private final CareerAssistantService careerAssistantService;

    public CareerAssistantController(CareerAssistantService careerAssistantService) {
        this.careerAssistantService = careerAssistantService;
    }

    @PostMapping("/chat")
    public ResponseEntity<CareerChatResponse> chat(
        @AuthenticationPrincipal User currentUser,
        @Valid @RequestBody CareerChatRequest request
    ) {
        if (currentUser == null) {
            throw new InvalidCredentialsException("Unauthorized");
        }
        return ResponseEntity.ok(careerAssistantService.chat(currentUser, request));
    }
}
