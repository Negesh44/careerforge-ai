package com.careerforge.backend.service;

import com.careerforge.backend.dto.job.JobPageResponse;
import com.careerforge.backend.dto.job.JobPostingResponse;
import com.careerforge.backend.exception.ResourceNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * Loads the sample development job catalog (not live openings) and provides
 * normalized skills and paginated lookups without requiring DB schema changes.
 */
@Service
public class JobCatalogService {

    public static final int DEFAULT_PAGE_SIZE = 10;
    public static final int MAX_PAGE_SIZE = 20;

    private final List<JobPostingResponse> jobs;
    private final Map<UUID, JobPostingResponse> jobsById;

    public JobCatalogService(ObjectMapper objectMapper, SkillDictionary skillDictionary) {
        List<JobPostingResponse> loaded = loadSampleJobs(objectMapper, skillDictionary);
        this.jobs = Collections.unmodifiableList(loaded);
        this.jobsById = loaded.stream()
            .collect(Collectors.toUnmodifiableMap(JobPostingResponse::getId, Function.identity()));
    }

    public List<JobPostingResponse> getAllJobs() {
        return jobs;
    }

    public JobPageResponse getJobs(int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(MAX_PAGE_SIZE, Math.max(1, size));

        int totalElements = jobs.size();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / safeSize);

        int fromIndex = safePage * safeSize;
        List<JobPostingResponse> slice = fromIndex >= totalElements
            ? List.of()
            : jobs.subList(fromIndex, Math.min(fromIndex + safeSize, totalElements));

        return JobPageResponse.builder()
            .content(slice)
            .page(safePage)
            .size(safeSize)
            .totalElements(totalElements)
            .totalPages(totalPages)
            .build();
    }

    public JobPostingResponse getJobById(UUID id) {
        JobPostingResponse job = jobsById.get(id);
        if (job == null) {
            throw new ResourceNotFoundException("Job not found");
        }
        return job;
    }

    private List<JobPostingResponse> loadSampleJobs(
        ObjectMapper objectMapper,
        SkillDictionary skillDictionary
    ) {
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream("data/sample_jobs.json")) {
            if (stream == null) {
                throw new IllegalStateException("Missing classpath resource data/sample_jobs.json");
            }
            List<JobPostingResponse> rawJobs = objectMapper.readValue(
                stream,
                new TypeReference<List<JobPostingResponse>>() {}
            );
            return rawJobs.stream()
                .map(job -> JobPostingResponse.builder()
                    .id(job.getId())
                    .title(job.getTitle())
                    .company(job.getCompany())
                    .location(job.getLocation())
                    .employmentType(job.getEmploymentType())
                    .experienceRequired(job.getExperienceRequired())
                    .description(job.getDescription())
                    .requiredSkills(skillDictionary.normalizeSkills(job.getRequiredSkills()))
                    .preferredSkills(skillDictionary.normalizeSkills(job.getPreferredSkills()))
                    .sampleData(job.isSampleData())
                    .build())
                .toList();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load sample jobs dataset", ex);
        }
    }
}
