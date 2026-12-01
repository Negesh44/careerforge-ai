package com.careerforge.backend.dto.dsa;

import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DsaProblemResponse {
    private UUID id;
    private String problemName;
    private String topic;
    private String difficulty;
    private boolean solved;
    private int attempts;
    private double timeTakenMinutes;
    private OffsetDateTime solvedAt;
}
