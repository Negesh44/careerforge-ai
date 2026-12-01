package com.careerforge.backend.dto.resume;

import java.math.BigDecimal;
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
public class ResumeSummaryResponse {
    private UUID id;
    private String fileName;
    private BigDecimal atsScore;
    private String scoreLabel;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
