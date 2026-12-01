package com.careerforge.backend.repository;

import com.careerforge.backend.entity.Interview;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InterviewRepository extends JpaRepository<Interview, UUID> {
    List<Interview> findByUserId(UUID userId);
}
