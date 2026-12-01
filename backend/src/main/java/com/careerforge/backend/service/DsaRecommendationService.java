package com.careerforge.backend.service;

import com.careerforge.backend.dto.dsa.DsaProblemResponse;
import com.careerforge.backend.dto.dsa.DsaRecommendation;
import com.careerforge.backend.dto.dsa.DsaSummaryResponse;
import com.careerforge.backend.dto.dsa.DsaTopicPerformance;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class DsaRecommendationService {

    private final Clock clock;

    @Autowired
    public DsaRecommendationService() {
        this(Clock.systemUTC());
    }

    public DsaRecommendationService(Clock clock) {
        this.clock = clock;
    }

    public List<DsaRecommendation> generateRecommendations(
        List<DsaProblemResponse> problems,
        DsaSummaryResponse summary,
        List<DsaTopicPerformance> topicPerformances
    ) {
        if (summary.getTotalProblems() == 0) {
            return List.of(
                DsaRecommendation.builder()
                    .priority("HIGH")
                    .topic("Arrays")
                    .difficulty("EASY")
                    .reason("No DSA problems logged yet")
                    .recommendedCount(5)
                    .advice("Start with foundational Array problems to build momentum and establish baseline metrics.")
                    .build()
            );
        }

        List<DsaRecommendation> recommendations = new ArrayList<>();

        for (DsaTopicPerformance topic : topicPerformances) {
            if ("WEAK".equals(topic.getClassification()) || "MODERATE".equals(topic.getClassification())) {
                String priority = "WEAK".equals(topic.getClassification()) ? "HIGH" : "MEDIUM";
                String difficulty = (topic.getSolveRate() < 55.0 || topic.getSolved() == 0) ? "EASY" : "MEDIUM";
                int count = "WEAK".equals(topic.getClassification()) ? 5 : 3;

                recommendations.add(DsaRecommendation.builder()
                    .priority(priority)
                    .topic(topic.getTopic())
                    .difficulty(difficulty)
                    .reason(buildTopicReason(topic))
                    .recommendedCount(count)
                    .advice(topicAdvice(topic.getTopic()))
                    .build());
            }
            if (recommendations.size() >= 3) {
                break;
            }
        }

        // Difficulty check: Medium problems low solve rate or missing Medium/Hard progression
        long mediumAttempted = problems.stream().filter(p -> "MEDIUM".equals(p.getDifficulty())).count();
        long mediumSolved = summary.getEasySolved() + summary.getMediumSolved() + summary.getHardSolved() > 0
            ? summary.getMediumSolved()
            : 0L;
        if (mediumAttempted > 0 && ((double) mediumSolved / mediumAttempted) < 0.60) {
            recommendations.add(DsaRecommendation.builder()
                .priority("HIGH")
                .topic(pickWeakestOrDefaultTopic(topicPerformances))
                .difficulty("MEDIUM")
                .reason("Low solve rate on Medium difficulty problems")
                .recommendedCount(5)
                .advice("Increase medium-level problem practice before attempting more Hard problems.")
                .build());
        } else if (summary.getSolvedProblems() >= 5 && summary.getMediumSolved() == 0 && summary.getHardSolved() == 0) {
            recommendations.add(DsaRecommendation.builder()
                .priority("MEDIUM")
                .topic(topicPerformances.isEmpty() ? "Arrays" : topicPerformances.get(0).getTopic())
                .difficulty("MEDIUM")
                .reason("All solved problems so far are Easy difficulty")
                .recommendedCount(4)
                .advice("Progress from Easy drills into Medium-difficulty problems to strengthen interview readiness.")
                .build());
        }

        // Average solving time check
        if (summary.getAverageTimeMinutes() > 40.0) {
            recommendations.add(DsaRecommendation.builder()
                .priority("MEDIUM")
                .topic(pickWeakestOrDefaultTopic(topicPerformances))
                .difficulty("MEDIUM")
                .reason(String.format("High average solving time (%.1f min)", summary.getAverageTimeMinutes()))
                .recommendedCount(4)
                .advice("Practice timed problem-solving sessions.")
                .build());
        }

        // Recent activity check (last 7 days)
        if (!problems.isEmpty()) {
            OffsetDateTime sevenDaysAgo = OffsetDateTime.now(clock).minusDays(7);
            long solvedLast7Days = problems.stream()
                .filter(DsaProblemResponse::isSolved)
                .filter(p -> p.getSolvedAt() != null && !p.getSolvedAt().isBefore(sevenDaysAgo))
                .count();
            if (solvedLast7Days == 0) {
                recommendations.add(DsaRecommendation.builder()
                    .priority("HIGH")
                    .topic(pickWeakestOrDefaultTopic(topicPerformances))
                    .difficulty("EASY")
                    .reason("No problems solved in the past 7 days")
                    .recommendedCount(3)
                    .advice("Solve at least 2–3 problems this week to rebuild consistency.")
                    .build());
            }
        }

        // Breadth check if user only practiced 1 topic
        if (topicPerformances.size() == 1) {
            String nextTopic = "Arrays".equals(topicPerformances.get(0).getTopic()) ? "Strings" : "Arrays";
            recommendations.add(DsaRecommendation.builder()
                .priority("MEDIUM")
                .topic(nextTopic)
                .difficulty("EASY")
                .reason("Practice history is currently concentrated in a single topic")
                .recommendedCount(4)
                .advice("Expand topic breadth into " + nextTopic + " to cover core interview patterns.")
                .build());
        }

        if (recommendations.isEmpty()) {
            recommendations.add(DsaRecommendation.builder()
                .priority("LOW")
                .topic("Dynamic Programming")
                .difficulty("HARD")
                .reason("Strong current performance across practiced topics")
                .recommendedCount(3)
                .advice("Challenge yourself with mixed timed sets combining Medium and Hard problems.")
                .build());
        }

        return recommendations;
    }

    private String pickWeakestOrDefaultTopic(List<DsaTopicPerformance> topics) {
        return topics.isEmpty() ? "Arrays" : topics.get(0).getTopic();
    }

    private String buildTopicReason(DsaTopicPerformance topic) {
        if (topic.getSolveRate() < 60.0 && topic.getAverageTimeMinutes() > 35.0) {
            return "Low solve rate and high average solving time";
        }
        if (topic.getSolveRate() < 60.0) {
            return String.format("Low solve rate (%.1f%%)", topic.getSolveRate());
        }
        if (topic.getAverageTimeMinutes() > 35.0) {
            return String.format("High average solving time (%.1f min)", topic.getAverageTimeMinutes());
        }
        return "Needs additional problem volume to consolidate mastery";
    }

    private String topicAdvice(String topic) {
        return switch (topic) {
            case "Dynamic Programming" -> "Practice basic 1D DP before moving to advanced DP.";
            case "Graphs" -> "Practice BFS and DFS before weighted graph algorithms.";
            case "Backtracking" -> "Master recursion trees and subset/permutation templates before constraint-heavy puzzles.";
            case "Trees", "BST" -> "Strengthen recursive DFS traversals and BFS level-order problems.";
            case "Sliding Window", "Two Pointers" -> "Focus on pointer invariants and window-shrinking conditions.";
            case "Binary Search" -> "Practice binary search on monotonic answer spaces.";
            case "Heap / Priority Queue" -> "Focus on top-k and merge-k pattern problems using heaps.";
            default -> "Practice foundational " + topic + " patterns before moving to timed Medium drills.";
        };
    }
}
