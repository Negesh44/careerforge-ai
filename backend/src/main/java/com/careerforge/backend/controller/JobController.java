package com.careerforge.backend.controller;

import com.careerforge.backend.dto.job.JobMatchesResponse;
import com.careerforge.backend.dto.job.JobPageResponse;
import com.careerforge.backend.dto.job.JobPostingResponse;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.exception.InvalidCredentialsException;
import com.careerforge.backend.service.JobCatalogService;
import com.careerforge.backend.service.JobMatchingService;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs")
public class JobController {

    private final JobCatalogService jobCatalogService;
    private final JobMatchingService jobMatchingService;

    public JobController(
        JobCatalogService jobCatalogService,
        JobMatchingService jobMatchingService
    ) {
        this.jobCatalogService = jobCatalogService;
        this.jobMatchingService = jobMatchingService;
    }

    @GetMapping
    public ResponseEntity<JobPageResponse> listJobs(
        @RequestParam(name = "page", defaultValue = "0") int page,
        @RequestParam(name = "size", defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(jobCatalogService.getJobs(page, size));
    }

    @GetMapping("/matches")
    public ResponseEntity<JobMatchesResponse> getJobMatches(
        @AuthenticationPrincipal User currentUser,
        @RequestParam(name = "limit", defaultValue = "10") int limit
    ) {
        if (currentUser == null) {
            throw new InvalidCredentialsException("Unauthorized");
        }
        return ResponseEntity.ok(jobMatchingService.getMatchesForUser(currentUser, limit));
    }

    @GetMapping("/{id}")
    public ResponseEntity<JobPostingResponse> getJobById(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(jobCatalogService.getJobById(id));
    }
}
