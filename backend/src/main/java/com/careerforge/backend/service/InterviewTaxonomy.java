package com.careerforge.backend.service;

import com.careerforge.backend.exception.InvalidInterviewInputException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class InterviewTaxonomy {

    public static final int DEFAULT_QUESTION_COUNT = 5;
    public static final int MIN_QUESTIONS = 3;
    public static final int MAX_QUESTIONS = 10;

    public static final Set<String> VALID_TYPES = Set.of("TECHNICAL", "HR", "BEHAVIORAL", "MIXED");

    public static final List<String> VALID_ROLES = List.of(
        "Software Engineer",
        "Full Stack Developer",
        "Java Developer",
        "Python Developer",
        "AI/ML Engineer",
        "Data Analyst",
        "Data Scientist",
        "Backend Developer",
        "Frontend Developer"
    );

    private static final Map<String, String> ROLE_LOOKUP = buildRoleLookup();

    private static Map<String, String> buildRoleLookup() {
        Map<String, String> map = new LinkedHashMap<>();
        for (String role : VALID_ROLES) {
            map.put(role.toLowerCase(Locale.ROOT), role);
        }
        return Map.copyOf(map);
    }

    public String normalizeType(String rawType) {
        if (rawType == null || rawType.isBlank()) {
            throw new InvalidInterviewInputException("Interview type is required");
        }
        String normalized = rawType.trim().toUpperCase(Locale.ROOT);
        if (!VALID_TYPES.contains(normalized)) {
            throw new InvalidInterviewInputException("Unsupported interview type: " + rawType);
        }
        return normalized;
    }

    public String normalizeRole(String rawRole) {
        if (rawRole == null || rawRole.isBlank()) {
            throw new InvalidInterviewInputException("Target role is required");
        }
        String canonical = ROLE_LOOKUP.get(rawRole.trim().toLowerCase(Locale.ROOT));
        if (canonical == null) {
            throw new InvalidInterviewInputException("Unsupported target role: " + rawRole);
        }
        return canonical;
    }

    public int validateQuestionCount(Integer questionCount) {
        int count = questionCount != null ? questionCount : DEFAULT_QUESTION_COUNT;
        if (count < MIN_QUESTIONS || count > MAX_QUESTIONS) {
            throw new InvalidInterviewInputException(
                "Question count must be between " + MIN_QUESTIONS + " and " + MAX_QUESTIONS
            );
        }
        return count;
    }

    public String classifyPerformanceLevel(int overallScore) {
        if (overallScore >= 90) {
            return "EXCELLENT";
        }
        if (overallScore >= 75) {
            return "VERY_GOOD";
        }
        if (overallScore >= 60) {
            return "GOOD";
        }
        if (overallScore >= 40) {
            return "DEVELOPING";
        }
        return "NEEDS_MAJOR_IMPROVEMENT";
    }
}
