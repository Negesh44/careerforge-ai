package com.careerforge.backend.repository;

import com.careerforge.backend.entity.DsaProgress;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DsaProgressRepository extends JpaRepository<DsaProgress, UUID> {
    List<DsaProgress> findByUserId(UUID userId);
}
