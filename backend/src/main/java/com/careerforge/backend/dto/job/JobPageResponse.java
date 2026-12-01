package com.careerforge.backend.dto.job;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobPageResponse {
    private List<JobPostingResponse> content;
    private int page;
    private int size;
    private long totalElements;
    private int totalPages;
}
