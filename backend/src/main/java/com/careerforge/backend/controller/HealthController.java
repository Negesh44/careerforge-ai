package com.careerforge.backend.controller;

import com.careerforge.backend.dto.ml.MlHealthResponse;
import com.careerforge.backend.service.MlPredictionService;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    private final MlPredictionService mlPredictionService;

    public HealthController(MlPredictionService mlPredictionService) {
        this.mlPredictionService = mlPredictionService;
    }

    @GetMapping("/api/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
            "status", "UP",
            "service", "CareerForge Backend"
        ));
    }

    @GetMapping("/api/health/ml")
    public ResponseEntity<MlHealthResponse> mlHealth() {
        return ResponseEntity.ok(mlPredictionService.checkMlHealth());
    }
}
