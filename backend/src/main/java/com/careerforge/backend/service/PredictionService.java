package com.careerforge.backend.service;

import com.careerforge.backend.dto.ml.PlacementPredictionRequest;
import com.careerforge.backend.dto.ml.PlacementPredictionResponse;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.exception.InvalidCredentialsException;
import org.springframework.stereotype.Service;

/**
 * Coordinates placement readiness prediction requests for authenticated users.
 *
 * Note on persistence: the existing Step 2 `predictions` table currently stores
 * (id, user_id, readiness_score, model_version, created_at) and does not include
 * columns for predicted_status or confidence. Per Step 7 constraints, the database
 * schema is kept unchanged and predictions are returned without persistence until
 * a later schema migration adds those fields.
 */
@Service
public class PredictionService {

    private final MlPredictionService mlPredictionService;

    public PredictionService(MlPredictionService mlPredictionService) {
        this.mlPredictionService = mlPredictionService;
    }

    public PlacementPredictionResponse predictPlacementReadiness(
        User authenticatedUser,
        PlacementPredictionRequest request
    ) {
        if (authenticatedUser == null || authenticatedUser.getId() == null) {
            throw new InvalidCredentialsException("Unauthorized");
        }
        return mlPredictionService.predictPlacementReadiness(request);
    }
}
