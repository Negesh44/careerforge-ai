package com.careerforge.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careerforge.backend.dto.dsa.DsaProblemResponse;
import com.careerforge.backend.dto.dsa.DsaRecommendation;
import com.careerforge.backend.dto.dsa.DsaSummaryResponse;
import com.careerforge.backend.dto.dsa.DsaTopicPerformance;
import com.careerforge.backend.dto.dsa.DsaTrendResponse;
import com.careerforge.backend.exception.InvalidDsaInputException;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DsaAnalyticsServiceTest {

    private final Clock fixedClock = Clock.fixed(Instant.parse("2026-12-01T10:00:00Z"), ZoneOffset.UTC);
    private final DsaAnalyticsService analyticsService = new DsaAnalyticsService(fixedClock);
    private final DsaRecommendationService recommendationService = new DsaRecommendationService(fixedClock);
    private final DsaTaxonomy taxonomy = new DsaTaxonomy();

    @Test
    void taxonomy_normalizesTopicsAndDifficultiesAndRejectsInvalid() {
        assertThat(taxonomy.normalizeTopic("DP")).isEqualTo("Dynamic Programming");
        assertThat(taxonomy.normalizeTopic("DynamicProgramming")).isEqualTo("Dynamic Programming");
        assertThat(taxonomy.normalizeTopic("hashmap")).isEqualTo("Hashing");
        assertThat(taxonomy.normalizeDifficulty("easy")).isEqualTo("EASY");
        assertThat(taxonomy.normalizeDifficulty("Med")).isEqualTo("MEDIUM");

        assertThatThrownBy(() -> taxonomy.normalizeTopic("Unknown Topic"))
            .isInstanceOf(InvalidDsaInputException.class);
        assertThatThrownBy(() -> taxonomy.normalizeDifficulty("IMPOSSIBLE"))
            .isInstanceOf(InvalidDsaInputException.class);
    }

    @Test
    void zeroProblems_returnsBeginnerSummaryAndStarterRecommendation() {
        List<DsaTopicPerformance> topics = analyticsService.computeTopicPerformanceFromProblems(List.of());
        DsaSummaryResponse summary = analyticsService.computeSummaryFromProblems(List.of(), topics);
        List<DsaRecommendation> recs = recommendationService.generateRecommendations(List.of(), summary, topics);

        assertThat(summary.getTotalProblems()).isZero();
        assertThat(summary.getSolvedProblems()).isZero();
        assertThat(summary.getDsaReadinessScore()).isZero();
        assertThat(summary.getReadinessLevel()).isEqualTo("BEGINNER");
        assertThat(topics).isEmpty();
        assertThat(recs).hasSize(1);
        assertThat(recs.get(0).getTopic()).isEqualTo("Arrays");
    }

    @Test
    void edgeCases_onlyEasyOneTopicZeroTimeManyAttemptsNoRecentActivity() {
        OffsetDateTime twentyDaysAgo = OffsetDateTime.now(fixedClock).minusDays(20);
        List<DsaProblemResponse> problems = List.of(
            DsaProblemResponse.builder().id(UUID.randomUUID()).problemName("P1").topic("Arrays").difficulty("EASY")
                .solved(true).attempts(5).timeTakenMinutes(0.0).solvedAt(twentyDaysAgo).build(),
            DsaProblemResponse.builder().id(UUID.randomUUID()).problemName("P2").topic("Arrays").difficulty("EASY")
                .solved(true).attempts(4).timeTakenMinutes(0.0).solvedAt(twentyDaysAgo).build(),
            DsaProblemResponse.builder().id(UUID.randomUUID()).problemName("P3").topic("Arrays").difficulty("EASY")
                .solved(true).attempts(1).timeTakenMinutes(0.0).solvedAt(twentyDaysAgo).build(),
            DsaProblemResponse.builder().id(UUID.randomUUID()).problemName("P4").topic("Arrays").difficulty("EASY")
                .solved(true).attempts(1).timeTakenMinutes(0.0).solvedAt(twentyDaysAgo).build(),
            DsaProblemResponse.builder().id(UUID.randomUUID()).problemName("P5").topic("Arrays").difficulty("EASY")
                .solved(true).attempts(1).timeTakenMinutes(0.0).solvedAt(twentyDaysAgo).build()
        );

        List<DsaTopicPerformance> topics = analyticsService.computeTopicPerformanceFromProblems(problems);
        DsaSummaryResponse summary = analyticsService.computeSummaryFromProblems(problems, topics);
        List<DsaRecommendation> recs = recommendationService.generateRecommendations(problems, summary, topics);

        assertThat(summary.getSolvedProblems()).isEqualTo(5);
        assertThat(summary.getEasySolved()).isEqualTo(5);
        assertThat(summary.getMediumSolved()).isZero();
        assertThat(summary.getCurrentStreakDays()).isZero();
        assertThat(summary.getAverageTimeMinutes()).isEqualTo(0.0);
        assertThat(topics).hasSize(1);
        assertThat(topics.get(0).getWeaknessScore()).isGreaterThan(0);
        assertThat(recs).anyMatch(r -> r.getAdvice().contains("rebuild consistency"));
        assertThat(recs).anyMatch(r -> r.getAdvice().contains("Medium-difficulty"));
        assertThat(recs).anyMatch(r -> r.getAdvice().contains("Expand topic breadth"));
    }

    @Test
    void mixedDifficulties_computesStrongVsWeakTopicsStreakAndWeeklyTrends() {
        OffsetDateTime today = OffsetDateTime.now(fixedClock);
        OffsetDateTime yesterday = today.minusDays(1);
        OffsetDateTime lastWeek = today.minusDays(8);

        List<DsaProblemResponse> problems = List.of(
            // Strong Arrays
            DsaProblemResponse.builder().id(UUID.randomUUID()).problemName("Two Sum").topic("Arrays").difficulty("EASY")
                .solved(true).attempts(1).timeTakenMinutes(12.0).solvedAt(lastWeek).build(),
            DsaProblemResponse.builder().id(UUID.randomUUID()).problemName("3Sum").topic("Arrays").difficulty("MEDIUM")
                .solved(true).attempts(1).timeTakenMinutes(18.0).solvedAt(yesterday).build(),
            DsaProblemResponse.builder().id(UUID.randomUUID()).problemName("Max Subarray").topic("Arrays").difficulty("MEDIUM")
                .solved(true).attempts(1).timeTakenMinutes(16.0).solvedAt(today).build(),
            DsaProblemResponse.builder().id(UUID.randomUUID()).problemName("Trapping Rain Water").topic("Arrays").difficulty("HARD")
                .solved(true).attempts(1).timeTakenMinutes(22.0).solvedAt(today).build(),
            DsaProblemResponse.builder().id(UUID.randomUUID()).problemName("Product Except Self").topic("Arrays").difficulty("MEDIUM")
                .solved(true).attempts(1).timeTakenMinutes(15.0).solvedAt(today).build(),
            // Weak DP
            DsaProblemResponse.builder().id(UUID.randomUUID()).problemName("Edit Distance").topic("Dynamic Programming").difficulty("HARD")
                .solved(false).attempts(4).timeTakenMinutes(58.0).solvedAt(today).build(),
            DsaProblemResponse.builder().id(UUID.randomUUID()).problemName("Coin Change").topic("Dynamic Programming").difficulty("MEDIUM")
                .solved(false).attempts(3).timeTakenMinutes(52.0).solvedAt(yesterday).build()
        );

        List<DsaTopicPerformance> topics = analyticsService.computeTopicPerformanceFromProblems(problems);
        DsaSummaryResponse summary = analyticsService.computeSummaryFromProblems(problems, topics);
        List<DsaRecommendation> recs = recommendationService.generateRecommendations(problems, summary, topics);
        List<DsaTrendResponse> trends = analyticsService.computeWeeklyTrendsFromProblems(problems);

        assertThat(topics.get(0).getTopic()).isEqualTo("Dynamic Programming");
        assertThat(topics.get(0).getStatus()).isEqualTo("WEAK");
        assertThat(topics.get(0).getClassification()).isEqualTo("WEAK");
        assertThat(topics.get(0).getTotalProblems()).isEqualTo(2);
        assertThat(topics.get(0).getAverageAttempts()).isEqualTo(3.5);
        assertThat(topics.get(1).getTopic()).isEqualTo("Arrays");
        assertThat(topics.get(1).getStatus()).isEqualTo("STRONG");

        assertThat(summary.getCurrentStreakDays()).isEqualTo(2);
        assertThat(summary.getUnsolvedProblems()).isEqualTo(2);
        assertThat(summary.getEasySolved()).isEqualTo(1);
        assertThat(summary.getMediumSolved()).isEqualTo(3);
        assertThat(summary.getHardSolved()).isEqualTo(1);
        assertThat(summary.getWeakTopics()).containsExactly("Dynamic Programming");

        assertThat(recs).anyMatch(r -> "Dynamic Programming".equals(r.getTopic()) && "HIGH".equals(r.getPriority()));
        assertThat(trends).hasSize(2);
        assertThat(trends.get(0).getWeek()).isEqualTo("2026-11-23");
        assertThat(trends.get(0).getProblemsAttempted()).isEqualTo(1);
        assertThat(trends.get(0).getProblemsSolved()).isEqualTo(1);
        assertThat(trends.get(0).getEasySolved()).isEqualTo(1);
        assertThat(trends.get(1).getWeek()).isEqualTo("2026-11-30");
        assertThat(trends.get(1).getProblemsAttempted()).isEqualTo(6);
        assertThat(trends.get(1).getProblemsSolved()).isEqualTo(4);

        // Single-attempt topic should report INSUFFICIENT_DATA instead of WEAK
        List<DsaProblemResponse> singleAttempt = List.of(
            DsaProblemResponse.builder().id(UUID.randomUUID()).problemName("Burst Balloons")
                .topic("Graphs").difficulty("HARD").solved(false).attempts(2).timeTakenMinutes(50.0)
                .solvedAt(today).build()
        );
        List<DsaTopicPerformance> singleTopic = analyticsService.computeTopicPerformanceFromProblems(singleAttempt);
        assertThat(singleTopic.get(0).getStatus()).isEqualTo("INSUFFICIENT_DATA");
    }
}
