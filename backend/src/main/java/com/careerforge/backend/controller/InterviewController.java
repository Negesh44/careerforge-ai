package com.careerforge.backend.controller;

import com.careerforge.backend.dto.interview.InterviewAnswerResponse;
import com.careerforge.backend.dto.interview.InterviewHistoryItemDto;
import com.careerforge.backend.dto.interview.InterviewReportResponse;
import com.careerforge.backend.dto.interview.InterviewSessionResponse;
import com.careerforge.backend.dto.interview.StartInterviewRequest;
import com.careerforge.backend.dto.interview.SubmitAnswerRequest;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.exception.InvalidCredentialsException;
import com.careerforge.backend.service.InterviewService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/interviews")
public class InterviewController {

    private final InterviewService interviewService;

    public InterviewController(InterviewService interviewService) {
        this.interviewService = interviewService;
    }

    @PostMapping("/start")
    public ResponseEntity<InterviewSessionResponse> startInterview(
        @AuthenticationPrincipal User currentUser,
        @Valid @RequestBody StartInterviewRequest request
    ) {
        requireUser(currentUser);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(interviewService.startInterview(currentUser, request));
    }

    @PostMapping("/{id}/answer")
    public ResponseEntity<InterviewAnswerResponse> submitAnswer(
        @AuthenticationPrincipal User currentUser,
        @PathVariable("id") UUID id,
        @Valid @RequestBody SubmitAnswerRequest request
    ) {
        requireUser(currentUser);
        return ResponseEntity.ok(interviewService.submitAnswer(currentUser, id, request));
    }

    @PostMapping("/{id}/finish")
    public ResponseEntity<InterviewReportResponse> finishInterview(
        @AuthenticationPrincipal User currentUser,
        @PathVariable("id") UUID id
    ) {
        requireUser(currentUser);
        return ResponseEntity.ok(interviewService.finishInterview(currentUser, id));
    }

    @GetMapping
    public ResponseEntity<List<InterviewHistoryItemDto>> getInterviews(
        @AuthenticationPrincipal User currentUser
    ) {
        requireUser(currentUser);
        return ResponseEntity.ok(interviewService.getInterviews(currentUser));
    }

    @GetMapping("/{id}")
    public ResponseEntity<InterviewReportResponse> getInterview(
        @AuthenticationPrincipal User currentUser,
        @PathVariable("id") UUID id
    ) {
        requireUser(currentUser);
        return ResponseEntity.ok(interviewService.getInterview(currentUser, id));
    }

    private void requireUser(User user) {
        if (user == null) {
            throw new InvalidCredentialsException("Unauthorized");
        }
    }
}
