package com.careerforge.backend.service;

import com.careerforge.backend.dto.dsa.DsaProblemRequest;
import com.careerforge.backend.dto.dsa.DsaProblemResponse;
import com.careerforge.backend.dto.dsa.DsaRecommendation;
import com.careerforge.backend.dto.dsa.DsaSummaryResponse;
import com.careerforge.backend.dto.dsa.DsaTopicPerformance;
import com.careerforge.backend.dto.dsa.DsaTrendResponse;
import com.careerforge.backend.entity.DsaProgress;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.exception.InvalidCredentialsException;
import com.careerforge.backend.repository.DsaProgressRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Coordinates DSA problem logging, topic aggregate persistence into `dsa_progress`,
 * and ownership-scoped intelligence endpoints.
 *
 * Schema note: the existing `dsa_progress` table stores per-(user, topic) aggregates
 * (problems_solved, problems_attempted, accuracy, average_time, updated_at).
 * Individual problem entries (problemName, difficulty, per-problem attempts and solvedAt)
 * are kept in memory per user while topic aggregates are persisted to `dsa_progress`.
 */
@Service
public class DsaService {

    private final DsaTaxonomy dsaTaxonomy;
    private final DsaProgressRepository dsaProgressRepository;
    private final DsaAnalyticsService dsaAnalyticsService;
    private final DsaRecommendationService dsaRecommendationService;
    private final Map<UUID, List<DsaProblemResponse>> problemHistoryByUser = new ConcurrentHashMap<>();

    public DsaService(
        DsaTaxonomy dsaTaxonomy,
        DsaProgressRepository dsaProgressRepository,
        DsaAnalyticsService dsaAnalyticsService,
        DsaRecommendationService dsaRecommendationService
    ) {
        this.dsaTaxonomy = dsaTaxonomy;
        this.dsaProgressRepository = dsaProgressRepository;
        this.dsaAnalyticsService = dsaAnalyticsService;
        this.dsaRecommendationService = dsaRecommendationService;
    }

    @Transactional
    public DsaProblemResponse addProblem(User authenticatedUser, DsaProblemRequest request) {
        requireUser(authenticatedUser);

        String normalizedTopic = dsaTaxonomy.normalizeTopic(request.getTopic());
        String normalizedDifficulty = dsaTaxonomy.normalizeDifficulty(request.getDifficulty());
        String trimmedName = request.getProblemName().trim();
        boolean solved = Boolean.TRUE.equals(request.getSolved());
        int attempts = request.getAttempts();
        double timeTaken = request.getTimeTakenMinutes();

        DsaProblemResponse record = DsaProblemResponse.builder()
            .id(UUID.randomUUID())
            .problemName(trimmedName)
            .topic(normalizedTopic)
            .difficulty(normalizedDifficulty)
            .solved(solved)
            .attempts(attempts)
            .timeTakenMinutes(timeTaken)
            .solvedAt(OffsetDateTime.now(ZoneOffset.UTC))
            .build();

        problemHistoryByUser
            .computeIfAbsent(authenticatedUser.getId(), ignored -> Collections.synchronizedList(new ArrayList<>()))
            .add(record);

        upsertTopicAggregate(authenticatedUser, normalizedTopic, solved, timeTaken);
        return record;
    }

    @Transactional(readOnly = true)
    public List<DsaProblemResponse> getProblems(
        User authenticatedUser,
        String topicFilter,
        String difficultyFilter,
        Boolean solvedFilter
    ) {
        requireUser(authenticatedUser);

        String normalizedTopic = (topicFilter != null && !topicFilter.isBlank())
            ? dsaTaxonomy.normalizeTopic(topicFilter)
            : null;
        String normalizedDifficulty = (difficultyFilter != null && !difficultyFilter.isBlank())
            ? dsaTaxonomy.normalizeDifficulty(difficultyFilter)
            : null;

        List<DsaProblemResponse> userProblems = getHistorySnapshot(authenticatedUser.getId());
        return userProblems.stream()
            .filter(p -> normalizedTopic == null || normalizedTopic.equals(p.getTopic()))
            .filter(p -> normalizedDifficulty == null || normalizedDifficulty.equals(p.getDifficulty()))
            .filter(p -> solvedFilter == null || solvedFilter.equals(p.isSolved()))
            .sorted(Comparator.comparing(DsaProblemResponse::getSolvedAt).reversed())
            .toList();
    }

    @Transactional(readOnly = true)
    public DsaSummaryResponse getSummary(User authenticatedUser) {
        requireUser(authenticatedUser);
        List<DsaProblemResponse> problems = getHistorySnapshot(authenticatedUser.getId());
        if (!problems.isEmpty()) {
            List<DsaTopicPerformance> topics = dsaAnalyticsService.computeTopicPerformanceFromProblems(problems);
            return dsaAnalyticsService.computeSummaryFromProblems(problems, topics);
        }
        List<DsaProgress> aggregates = dsaProgressRepository.findByUserId(authenticatedUser.getId());
        List<DsaTopicPerformance> topics = dsaAnalyticsService.computeTopicPerformanceFromAggregates(aggregates);
        return dsaAnalyticsService.computeSummaryFromAggregates(aggregates, topics);
    }

    @Transactional(readOnly = true)
    public List<DsaTopicPerformance> getTopics(User authenticatedUser) {
        requireUser(authenticatedUser);
        List<DsaProblemResponse> problems = getHistorySnapshot(authenticatedUser.getId());
        if (!problems.isEmpty()) {
            return dsaAnalyticsService.computeTopicPerformanceFromProblems(problems);
        }
        List<DsaProgress> aggregates = dsaProgressRepository.findByUserId(authenticatedUser.getId());
        return dsaAnalyticsService.computeTopicPerformanceFromAggregates(aggregates);
    }

    @Transactional(readOnly = true)
    public List<DsaRecommendation> getRecommendations(User authenticatedUser) {
        requireUser(authenticatedUser);
        List<DsaProblemResponse> problems = getHistorySnapshot(authenticatedUser.getId());
        List<DsaTopicPerformance> topics = getTopics(authenticatedUser);
        DsaSummaryResponse summary = getSummary(authenticatedUser);
        return dsaRecommendationService.generateRecommendations(problems, summary, topics);
    }

    @Transactional(readOnly = true)
    public List<DsaTrendResponse> getTrends(User authenticatedUser) {
        requireUser(authenticatedUser);
        List<DsaProblemResponse> problems = getHistorySnapshot(authenticatedUser.getId());
        return dsaAnalyticsService.computeWeeklyTrendsFromProblems(problems);
    }

    private void upsertTopicAggregate(User user, String topic, boolean solved, double timeTakenMinutes) {
        DsaProgress progress = dsaProgressRepository.findByUserIdAndTopic(user.getId(), topic)
            .orElseGet(() -> DsaProgress.builder()
                .user(user)
                .topic(topic)
                .problemsSolved(0)
                .problemsAttempted(0)
                .accuracy(BigDecimal.ZERO)
                .averageTime(BigDecimal.ZERO)
                .build());

        int prevAttempted = progress.getProblemsAttempted() != null ? progress.getProblemsAttempted() : 0;
        int prevSolved = progress.getProblemsSolved() != null ? progress.getProblemsSolved() : 0;
        double prevAvgTime = progress.getAverageTime() != null ? progress.getAverageTime().doubleValue() : 0.0;

        int newAttempted = prevAttempted + 1;
        int newSolved = prevSolved + (solved ? 1 : 0);
        double newAccuracy = (newSolved * 100.0) / newAttempted;
        double newAvgTime = ((prevAvgTime * prevAttempted) + timeTakenMinutes) / newAttempted;

        progress.setProblemsAttempted(newAttempted);
        progress.setProblemsSolved(newSolved);
        progress.setAccuracy(BigDecimal.valueOf(newAccuracy).setScale(2, RoundingMode.HALF_UP));
        progress.setAverageTime(BigDecimal.valueOf(newAvgTime).setScale(2, RoundingMode.HALF_UP));

        dsaProgressRepository.save(progress);
    }

    private List<DsaProblemResponse> getHistorySnapshot(UUID userId) {
        List<DsaProblemResponse> stored = problemHistoryByUser.get(userId);
        if (stored == null) {
            return List.of();
        }
        synchronized (stored) {
            return new ArrayList<>(stored);
        }
    }

    private void requireUser(User user) {
        if (user == null || user.getId() == null) {
            throw new InvalidCredentialsException("Unauthorized");
        }
    }
}
