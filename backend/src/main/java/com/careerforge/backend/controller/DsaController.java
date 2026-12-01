package com.careerforge.backend.controller;

import com.careerforge.backend.dto.dsa.DsaProblemRequest;
import com.careerforge.backend.dto.dsa.DsaProblemResponse;
import com.careerforge.backend.dto.dsa.DsaRecommendation;
import com.careerforge.backend.dto.dsa.DsaSummaryResponse;
import com.careerforge.backend.dto.dsa.DsaTopicPerformance;
import com.careerforge.backend.dto.dsa.DsaTrendResponse;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.exception.InvalidCredentialsException;
import com.careerforge.backend.service.DsaService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dsa")
public class DsaController {

    private final DsaService dsaService;

    public DsaController(DsaService dsaService) {
        this.dsaService = dsaService;
    }

    @PostMapping("/problems")
    public ResponseEntity<DsaProblemResponse> addProblem(
        @AuthenticationPrincipal User currentUser,
        @Valid @RequestBody DsaProblemRequest request
    ) {
        requireUser(currentUser);
        return ResponseEntity.status(HttpStatus.CREATED).body(dsaService.addProblem(currentUser, request));
    }

    @GetMapping("/problems")
    public ResponseEntity<List<DsaProblemResponse>> getProblems(
        @AuthenticationPrincipal User currentUser,
        @RequestParam(name = "topic", required = false) String topic,
        @RequestParam(name = "difficulty", required = false) String difficulty,
        @RequestParam(name = "solved", required = false) Boolean solved
    ) {
        requireUser(currentUser);
        return ResponseEntity.ok(dsaService.getProblems(currentUser, topic, difficulty, solved));
    }

    @GetMapping("/summary")
    public ResponseEntity<DsaSummaryResponse> getSummary(@AuthenticationPrincipal User currentUser) {
        requireUser(currentUser);
        return ResponseEntity.ok(dsaService.getSummary(currentUser));
    }

    @GetMapping("/topics")
    public ResponseEntity<List<DsaTopicPerformance>> getTopics(@AuthenticationPrincipal User currentUser) {
        requireUser(currentUser);
        return ResponseEntity.ok(dsaService.getTopics(currentUser));
    }

    @GetMapping("/recommendations")
    public ResponseEntity<List<DsaRecommendation>> getRecommendations(
        @AuthenticationPrincipal User currentUser
    ) {
        requireUser(currentUser);
        return ResponseEntity.ok(dsaService.getRecommendations(currentUser));
    }

    @GetMapping("/trends")
    public ResponseEntity<List<DsaTrendResponse>> getTrends(@AuthenticationPrincipal User currentUser) {
        requireUser(currentUser);
        return ResponseEntity.ok(dsaService.getTrends(currentUser));
    }

    private void requireUser(User user) {
        if (user == null) {
            throw new InvalidCredentialsException("Unauthorized");
        }
    }
}
