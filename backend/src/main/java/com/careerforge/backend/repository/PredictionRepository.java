package com.careerforge.backend.repository;

import com.careerforge.backend.entity.Prediction;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PredictionRepository extends JpaRepository<Prediction, UUID> {
    List<Prediction> findByUserIdOrderByCreatedAtDesc(UUID userId);
}
