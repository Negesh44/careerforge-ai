package com.careerforge.backend.service;

import com.careerforge.backend.dto.dsa.DsaProblemResponse;
import com.careerforge.backend.dto.dsa.DsaSummaryResponse;
import com.careerforge.backend.dto.dsa.DsaTopicPerformance;
import com.careerforge.backend.dto.dsa.DsaTrendResponse;
import com.careerforge.backend.entity.DsaProgress;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class DsaAnalyticsService {

    private static final int WEAK_THRESHOLD = 65;
    private static final int MODERATE_THRESHOLD = 35;

    private final Clock clock;

    @Autowired
    public DsaAnalyticsService() {
        this(Clock.systemUTC());
    }

    public DsaAnalyticsService(Clock clock) {
        this.clock = clock;
    }

    public List<DsaTopicPerformance> computeTopicPerformanceFromProblems(List<DsaProblemResponse> problems) {
        if (problems == null || problems.isEmpty()) {
            return List.of();
        }

        Map<String, List<DsaProblemResponse>> byTopic = new LinkedHashMap<>();
        for (DsaProblemResponse p : problems) {
            byTopic.computeIfAbsent(p.getTopic(), ignored -> new ArrayList<>()).add(p);
        }

        OffsetDateTime fourteenDaysAgo = OffsetDateTime.now(clock).minusDays(14);
        List<DsaTopicPerformance> result = new ArrayList<>(byTopic.size());

        for (Map.Entry<String, List<DsaProblemResponse>> entry : byTopic.entrySet()) {
            String topic = entry.getKey();
            List<DsaProblemResponse> list = entry.getValue();

            int attempted = list.size();
            int solved = (int) list.stream().filter(DsaProblemResponse::isSolved).count();
            double solveRate = roundOneDecimal((solved * 100.0) / attempted);
            double avgTime = roundOneDecimal(
                list.stream().mapToDouble(DsaProblemResponse::getTimeTakenMinutes).average().orElse(0.0)
            );
            double avgAttempts = list.stream().mapToInt(DsaProblemResponse::getAttempts).average().orElse(1.0);

            long recentSolvedCount = list.stream()
                .filter(DsaProblemResponse::isSolved)
                .filter(p -> p.getSolvedAt() != null && !p.getSolvedAt().isBefore(fourteenDaysAgo))
                .count();
            boolean onlyEasySolved = solved > 0 && list.stream()
                .filter(DsaProblemResponse::isSolved)
                .noneMatch(p -> "MEDIUM".equals(p.getDifficulty()) || "HARD".equals(p.getDifficulty()));

            int weakness = computeWeaknessScore(
                attempted,
                solved,
                avgTime,
                avgAttempts,
                recentSolvedCount,
                onlyEasySolved
            );
            String status = classifyWeakness(attempted, weakness);
            String reason = buildWeaknessReason(status, solveRate, avgTime, avgAttempts, recentSolvedCount, onlyEasySolved);
            String recDifficulty = recommendTopicDifficulty(status, solveRate, solved, onlyEasySolved);

            result.add(DsaTopicPerformance.builder()
                .topic(topic)
                .totalProblems(attempted)
                .attempted(attempted)
                .solved(solved)
                .solveRate(solveRate)
                .averageTimeMinutes(avgTime)
                .averageAttempts(roundOneDecimal(avgAttempts))
                .weaknessScore(weakness)
                .status(status)
                .classification(status)
                .weaknessReason(reason)
                .recommendedDifficulty(recDifficulty)
                .build());
        }

        result.sort(Comparator.comparingInt(DsaTopicPerformance::getWeaknessScore).reversed()
            .thenComparing(DsaTopicPerformance::getTopic));
        return result;
    }

    public List<DsaTopicPerformance> computeTopicPerformanceFromAggregates(List<DsaProgress> aggregates) {
        if (aggregates == null || aggregates.isEmpty()) {
            return List.of();
        }
        OffsetDateTime fourteenDaysAgo = OffsetDateTime.now(clock).minusDays(14);
        List<DsaTopicPerformance> result = new ArrayList<>(aggregates.size());

        for (DsaProgress row : aggregates) {
            int attempted = row.getProblemsAttempted() != null ? row.getProblemsAttempted() : 0;
            int solved = row.getProblemsSolved() != null ? row.getProblemsSolved() : 0;
            double solveRate = attempted == 0 ? 0.0 : roundOneDecimal((solved * 100.0) / attempted);
            double avgTime = row.getAverageTime() != null ? roundOneDecimal(row.getAverageTime().doubleValue()) : 0.0;
            long recentSolved = (row.getUpdatedAt() != null && !row.getUpdatedAt().isBefore(fourteenDaysAgo) && solved > 0)
                ? 1L : 0L;

            int weakness = computeWeaknessScore(attempted, solved, avgTime, 1.0, recentSolved, false);
            String status = classifyWeakness(attempted, weakness);
            String reason = buildWeaknessReason(status, solveRate, avgTime, 1.0, recentSolved, false);
            String recDifficulty = recommendTopicDifficulty(status, solveRate, solved, false);

            result.add(DsaTopicPerformance.builder()
                .topic(row.getTopic())
                .totalProblems(attempted)
                .attempted(attempted)
                .solved(solved)
                .solveRate(solveRate)
                .averageTimeMinutes(avgTime)
                .averageAttempts(1.0)
                .weaknessScore(weakness)
                .status(status)
                .classification(status)
                .weaknessReason(reason)
                .recommendedDifficulty(recDifficulty)
                .build());
        }

        result.sort(Comparator.comparingInt(DsaTopicPerformance::getWeaknessScore).reversed()
            .thenComparing(DsaTopicPerformance::getTopic));
        return result;
    }

    /**
     * Deterministic topic weakness formula (0-100, higher = weaker):
     *   45 * (1 - solveRatio)                           [solve rate penalty]
     * + 25 * min(averageTimeMinutes / 60, 1)            [time efficiency penalty]
     * + 15 * min(max(averageAttempts - 1, 0) / 3, 1)    [retry/struggle penalty]
     * + (recentSolvedCount > 0 ? 0 : 8)                 [14-day recency penalty]
     * + 7 * (1 - min(solved / 5, 1))                    [low solved-volume penalty]
     * + (onlyEasySolved ? 8 : 0)                        [difficulty plateau penalty]
     */
    public int computeWeaknessScore(
        int attempted,
        int solved,
        double averageTimeMinutes,
        double averageAttempts,
        long recentSolvedCount,
        boolean onlyEasySolved
    ) {
        if (attempted <= 0) {
            return 100;
        }
        double solveRatio = Math.max(0.0, Math.min(1.0, (double) solved / attempted));
        double unsolvedComponent = 45.0 * (1.0 - solveRatio);
        double timeComponent = 25.0 * Math.min(Math.max(averageTimeMinutes, 0.0) / 60.0, 1.0);
        double retryComponent = 15.0 * Math.min(Math.max(averageAttempts - 1.0, 0.0) / 3.0, 1.0);
        double recencyPenalty = recentSolvedCount > 0 ? 0.0 : 8.0;
        double lowVolumePenalty = 7.0 * (1.0 - Math.min(solved / 5.0, 1.0));
        double easyOnlyPenalty = onlyEasySolved ? 8.0 : 0.0;

        int raw = (int) Math.round(
            unsolvedComponent + timeComponent + retryComponent + recencyPenalty + lowVolumePenalty + easyOnlyPenalty
        );
        return Math.max(0, Math.min(100, raw));
    }

    public String classifyWeakness(int weaknessScore) {
        if (weaknessScore >= WEAK_THRESHOLD) {
            return "WEAK";
        }
        if (weaknessScore >= MODERATE_THRESHOLD) {
            return "MODERATE";
        }
        return "STRONG";
    }

    public String classifyWeakness(int attempted, int weaknessScore) {
        if (attempted < 2) {
            return "INSUFFICIENT_DATA";
        }
        return classifyWeakness(weaknessScore);
    }

    private String buildWeaknessReason(
        String status,
        double solveRate,
        double avgTime,
        double avgAttempts,
        long recentSolvedCount,
        boolean onlyEasySolved
    ) {
        if ("INSUFFICIENT_DATA".equals(status)) {
            return "Attempted only once so far — solve a few more problems for a reliable signal.";
        }
        if ("STRONG".equals(status)) {
            return "Consistent solve rate and healthy solving efficiency across recent practice.";
        }
        List<String> reasons = new ArrayList<>();
        if (solveRate < 60.0) {
            reasons.add("low solve rate (" + solveRate + "%)");
        }
        if (avgTime > 35.0) {
            reasons.add("high solving time (" + avgTime + " min)");
        }
        if (avgAttempts > 2.0) {
            reasons.add("multiple retries (" + roundOneDecimal(avgAttempts) + " attempts)");
        }
        if (recentSolvedCount == 0) {
            reasons.add("no recent solved activity");
        }
        if (onlyEasySolved) {
            reasons.add("only Easy problems solved so far");
        }
        if (reasons.isEmpty()) {
            return "Moderate performance — steady mixed-difficulty practice will improve mastery.";
        }
        return "Driven by " + String.join(", ", reasons) + ".";
    }

    private String recommendTopicDifficulty(String status, double solveRate, int solved, boolean onlyEasySolved) {
        if ("INSUFFICIENT_DATA".equals(status)) {
            return solved == 0 ? "EASY" : "MEDIUM";
        }
        if ("WEAK".equals(status) || solveRate < 55.0 || solved == 0) {
            return "EASY";
        }
        if ("STRONG".equals(status) && !onlyEasySolved) {
            return "HARD";
        }
        return "MEDIUM";
    }

    public DsaSummaryResponse computeSummaryFromProblems(
        List<DsaProblemResponse> problems,
        List<DsaTopicPerformance> topics
    ) {
        if (problems == null || problems.isEmpty()) {
            return DsaSummaryResponse.builder()
                .totalProblems(0)
                .solvedProblems(0)
                .unsolvedProblems(0)
                .easySolved(0)
                .mediumSolved(0)
                .hardSolved(0)
                .solveRate(0.0)
                .averageTimeMinutes(0.0)
                .currentStreakDays(0)
                .dsaReadinessScore(0)
                .readinessLevel("BEGINNER")
                .readinessExplanation("Log your first problem attempts to compute your deterministic CareerForge DSA readiness score.")
                .weakTopics(List.of())
                .build();
        }

        int total = problems.size();
        int solved = 0;
        int easySolved = 0;
        int mediumSolved = 0;
        int hardSolved = 0;
        for (DsaProblemResponse p : problems) {
            if (p.isSolved()) {
                solved++;
                switch (p.getDifficulty()) {
                    case "EASY" -> easySolved++;
                    case "MEDIUM" -> mediumSolved++;
                    case "HARD" -> hardSolved++;
                    default -> { }
                }
            }
        }

        double solveRate = roundOneDecimal((solved * 100.0) / total);
        double avgTime = roundOneDecimal(
            problems.stream().mapToDouble(DsaProblemResponse::getTimeTakenMinutes).average().orElse(0.0)
        );
        int streakDays = computeStreakDays(problems);
        long activeDaysLast14 = countActiveDaysLast14(problems);
        int distinctSolvedTopics = (int) topics.stream().filter(t -> t.getSolved() > 0).count();

        int readiness = computeReadinessScore(
            solved,
            solveRate,
            mediumSolved,
            hardSolved,
            distinctSolvedTopics,
            activeDaysLast14,
            avgTime
        );
        List<String> weakTopics = topics.stream()
            .filter(t -> "WEAK".equals(t.getClassification()))
            .map(DsaTopicPerformance::getTopic)
            .toList();

        String readinessLevel = classifyReadinessLevel(readiness);
        return DsaSummaryResponse.builder()
            .totalProblems(total)
            .solvedProblems(solved)
            .unsolvedProblems(Math.max(0, total - solved))
            .easySolved(easySolved)
            .mediumSolved(mediumSolved)
            .hardSolved(hardSolved)
            .solveRate(solveRate)
            .averageTimeMinutes(avgTime)
            .currentStreakDays(streakDays)
            .dsaReadinessScore(readiness)
            .readinessLevel(readinessLevel)
            .readinessExplanation(buildReadinessExplanation(readinessLevel, solved, mediumSolved, hardSolved, distinctSolvedTopics, activeDaysLast14))
            .weakTopics(weakTopics)
            .build();
    }

    public DsaSummaryResponse computeSummaryFromAggregates(
        List<DsaProgress> aggregates,
        List<DsaTopicPerformance> topics
    ) {
        if (aggregates == null || aggregates.isEmpty()) {
            return computeSummaryFromProblems(List.of(), List.of());
        }
        int total = aggregates.stream().mapToInt(r -> r.getProblemsAttempted() != null ? r.getProblemsAttempted() : 0).sum();
        int solved = aggregates.stream().mapToInt(r -> r.getProblemsSolved() != null ? r.getProblemsSolved() : 0).sum();
        double solveRate = total == 0 ? 0.0 : roundOneDecimal((solved * 100.0) / total);

        double weightedTimeSum = 0.0;
        for (DsaProgress r : aggregates) {
            int attempted = r.getProblemsAttempted() != null ? r.getProblemsAttempted() : 0;
            double avg = r.getAverageTime() != null ? r.getAverageTime().doubleValue() : 0.0;
            weightedTimeSum += attempted * avg;
        }
        double avgTime = total == 0 ? 0.0 : roundOneDecimal(weightedTimeSum / total);
        int distinctSolvedTopics = (int) topics.stream().filter(t -> t.getSolved() > 0).count();

        OffsetDateTime fourteenDaysAgo = OffsetDateTime.now(clock).minusDays(14);
        long activeTopicUpdates = aggregates.stream()
            .filter(r -> r.getUpdatedAt() != null && !r.getUpdatedAt().isBefore(fourteenDaysAgo))
            .count();

        int readiness = computeReadinessScore(
            solved,
            solveRate,
            0,
            0,
            distinctSolvedTopics,
            Math.min(activeTopicUpdates, 7L),
            avgTime
        );
        List<String> weakTopics = topics.stream()
            .filter(t -> "WEAK".equals(t.getClassification()))
            .map(DsaTopicPerformance::getTopic)
            .toList();

        String readinessLevel = classifyReadinessLevel(readiness);
        return DsaSummaryResponse.builder()
            .totalProblems(total)
            .solvedProblems(solved)
            .unsolvedProblems(Math.max(0, total - solved))
            .easySolved(0)
            .mediumSolved(0)
            .hardSolved(0)
            .solveRate(solveRate)
            .averageTimeMinutes(avgTime)
            .currentStreakDays(0)
            .dsaReadinessScore(readiness)
            .readinessLevel(readinessLevel)
            .readinessExplanation(buildReadinessExplanation(readinessLevel, solved, 0, 0, distinctSolvedTopics, Math.min(activeTopicUpdates, 7L)))
            .weakTopics(weakTopics)
            .build();
    }

    public int computeReadinessScore(
        int solvedProblems,
        double solveRate,
        int mediumSolved,
        int hardSolved,
        int distinctSolvedTopics,
        long activeDaysLast14,
        double averageTimeMinutes
    ) {
        if (solvedProblems <= 0) {
            return 0;
        }
        double volumePts = 25.0 * Math.min(solvedProblems / 100.0, 1.0);
        double solveRatePts = 20.0 * Math.max(0.0, Math.min(1.0, solveRate / 100.0));
        double difficultyPts = 12.0 * Math.min(mediumSolved / 35.0, 1.0)
            + 8.0 * Math.min(hardSolved / 15.0, 1.0);
        double topicPts = 15.0 * Math.min(distinctSolvedTopics / 10.0, 1.0);
        double consistencyPts = 10.0 * Math.min(activeDaysLast14 / 7.0, 1.0);
        double efficiencyPts = 10.0 * (1.0 - Math.min(Math.max(averageTimeMinutes - 15.0, 0.0) / 45.0, 1.0));

        int total = (int) Math.round(
            volumePts + solveRatePts + difficultyPts + topicPts + consistencyPts + efficiencyPts
        );
        return Math.max(0, Math.min(100, total));
    }

    public String classifyReadinessLevel(int score) {
        if (score >= 80) return "STRONG";
        if (score >= 60) return "GOOD";
        if (score >= 40) return "DEVELOPING";
        return "BEGINNER";
    }

    public List<DsaTrendResponse> computeWeeklyTrendsFromProblems(List<DsaProblemResponse> problems) {
        if (problems == null || problems.isEmpty()) {
            return List.of();
        }
        Map<LocalDate, List<DsaProblemResponse>> byWeek = new TreeMap<>();
        for (DsaProblemResponse p : problems) {
            if (p.getSolvedAt() == null) {
                continue;
            }
            LocalDate day = p.getSolvedAt().withOffsetSameInstant(ZoneOffset.UTC).toLocalDate();
            LocalDate weekStart = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            byWeek.computeIfAbsent(weekStart, ignored -> new ArrayList<>()).add(p);
        }

        List<DsaTrendResponse> trends = new ArrayList<>(byWeek.size());
        for (Map.Entry<LocalDate, List<DsaProblemResponse>> entry : byWeek.entrySet()) {
            List<DsaProblemResponse> list = entry.getValue();
            int attempted = list.size();
            int solved = 0;
            int easy = 0;
            int medium = 0;
            int hard = 0;
            for (DsaProblemResponse p : list) {
                if (p.isSolved()) {
                    solved++;
                    if ("EASY".equals(p.getDifficulty())) easy++;
                    else if ("MEDIUM".equals(p.getDifficulty())) medium++;
                    else if ("HARD".equals(p.getDifficulty())) hard++;
                }
            }
            double avgTime = roundOneDecimal(
                list.stream().mapToDouble(DsaProblemResponse::getTimeTakenMinutes).average().orElse(0.0)
            );
            trends.add(DsaTrendResponse.builder()
                .week(entry.getKey().toString())
                .problemsAttempted(attempted)
                .problemsSolved(solved)
                .easySolved(easy)
                .mediumSolved(medium)
                .hardSolved(hard)
                .averageTimeMinutes(avgTime)
                .build());
        }
        return trends;
    }

    private String buildReadinessExplanation(
        String level,
        int solved,
        int mediumSolved,
        int hardSolved,
        int distinctSolvedTopics,
        long activeDaysLast14
    ) {
        return String.format(
            "%s readiness based on %d solved problems across %d topic(s) (%d Medium, %d Hard) and %d active day(s) in the last 2 weeks.",
            level, solved, distinctSolvedTopics, mediumSolved, hardSolved, activeDaysLast14
        );
    }

    private int computeStreakDays(List<DsaProblemResponse> problems) {
        Set<LocalDate> solvedDates = new TreeSet<>();
        for (DsaProblemResponse p : problems) {
            if (p.isSolved() && p.getSolvedAt() != null) {
                solvedDates.add(p.getSolvedAt().withOffsetSameInstant(ZoneOffset.UTC).toLocalDate());
            }
        }
        if (solvedDates.isEmpty()) {
            return 0;
        }
        LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        LocalDate cursor = solvedDates.contains(today) ? today : today.minusDays(1);
        if (!solvedDates.contains(cursor)) {
            return 0;
        }
        int streak = 0;
        while (solvedDates.contains(cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }

    private long countActiveDaysLast14(List<DsaProblemResponse> problems) {
        LocalDate cutoff = LocalDate.now(clock.withZone(ZoneOffset.UTC)).minusDays(13);
        return problems.stream()
            .filter(p -> p.isSolved() && p.getSolvedAt() != null)
            .map(p -> p.getSolvedAt().withOffsetSameInstant(ZoneOffset.UTC).toLocalDate())
            .filter(day -> !day.isBefore(cutoff))
            .distinct()
            .count();
    }

    private double roundOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
