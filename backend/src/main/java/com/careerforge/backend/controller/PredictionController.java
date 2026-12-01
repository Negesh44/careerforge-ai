package com.careerforge.backend.controller;

import com.careerforge.backend.dto.ml.PlacementPredictionRequest;
import com.careerforge.backend.dto.ml.PlacementPredictionResponse;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.exception.InvalidCredentialsException;
import com.careerforge.backend.service.PredictionService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/predictions")
public class PredictionController {

    private final PredictionService predictionService;

    public PredictionController(PredictionService predictionService) {
        this.predictionService = predictionService;
    }

    @PostMapping("/placement-readiness")
    public ResponseEntity<PlacementPredictionResponse> predictPlacementReadiness(
        @AuthenticationPrincipal User currentUser,
        @Valid @RequestBody PlacementPredictionRequest request
    ) {
        if (currentUser == null) {
            throw new InvalidCredentialsException("Unauthorized");
        }
        return ResponseEntity.ok(predictionService.predictPlacementReadiness(currentUser, request));
    }
}
