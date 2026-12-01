package com.careerforge.backend.controller;

import com.careerforge.backend.dto.MessageResponse;
import com.careerforge.backend.dto.resume.ResumeAnalysisResponse;
import com.careerforge.backend.dto.resume.ResumeSummaryResponse;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.exception.InvalidCredentialsException;
import com.careerforge.backend.service.ResumeService;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/resumes")
public class ResumeController {

    private final ResumeService resumeService;

    public ResumeController(ResumeService resumeService) {
        this.resumeService = resumeService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ResumeAnalysisResponse> uploadResume(
        @AuthenticationPrincipal User currentUser,
        @RequestParam("file") MultipartFile file
    ) {
        if (currentUser == null) {
            throw new InvalidCredentialsException("Unauthorized");
        }
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(resumeService.uploadAndAnalyze(currentUser, file));
    }

    @GetMapping
    public ResponseEntity<List<ResumeSummaryResponse>> getResumes(
        @AuthenticationPrincipal User currentUser
    ) {
        if (currentUser == null) {
            throw new InvalidCredentialsException("Unauthorized");
        }
        return ResponseEntity.ok(resumeService.listResumes(currentUser));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResumeSummaryResponse> getResumeById(
        @AuthenticationPrincipal User currentUser,
        @PathVariable("id") UUID id
    ) {
        if (currentUser == null) {
            throw new InvalidCredentialsException("Unauthorized");
        }
        return ResponseEntity.ok(resumeService.getResume(currentUser, id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<MessageResponse> deleteResume(
        @AuthenticationPrincipal User currentUser,
        @PathVariable("id") UUID id
    ) {
        if (currentUser == null) {
            throw new InvalidCredentialsException("Unauthorized");
        }
        return ResponseEntity.ok(resumeService.deleteResume(currentUser, id));
    }
}
