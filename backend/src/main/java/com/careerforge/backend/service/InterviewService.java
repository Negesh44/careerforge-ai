package com.careerforge.backend.service;

import com.careerforge.backend.dto.interview.AnswerEvaluationDto;
import com.careerforge.backend.dto.interview.InterviewAnswerResponse;
import com.careerforge.backend.dto.interview.InterviewHistoryItemDto;
import com.careerforge.backend.dto.interview.InterviewQaItemDto;
import com.careerforge.backend.dto.interview.InterviewQuestionDto;
import com.careerforge.backend.dto.interview.InterviewReportResponse;
import com.careerforge.backend.dto.interview.InterviewSessionResponse;
import com.careerforge.backend.dto.interview.StartInterviewRequest;
import com.careerforge.backend.dto.interview.SubmitAnswerRequest;
import com.careerforge.backend.dto.ml.AiEvaluateRequest;
import com.careerforge.backend.dto.ml.AiEvaluateResponse;
import com.careerforge.backend.dto.ml.AiFinalReportRequest;
import com.careerforge.backend.dto.ml.AiFinalReportResponse;
import com.careerforge.backend.dto.ml.AiQaEvaluationInput;
import com.careerforge.backend.dto.ml.AiQuestionRequest;
import com.careerforge.backend.dto.ml.AiQuestionResponse;
import com.careerforge.backend.dto.ml.RagUserContext;
import com.careerforge.backend.entity.Interview;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.exception.InvalidCredentialsException;
import com.careerforge.backend.exception.InvalidInterviewStateException;
import com.careerforge.backend.exception.ResourceNotFoundException;
import com.careerforge.backend.repository.InterviewRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/**
 * Manages ownership-scoped AI mock interview sessions.
 *
 * Schema compatibility note: existing `interviews` table stores
 * (id, user_id, interview_type, score, feedback, created_at).
 * Active IN_PROGRESS sessions live in memory in `sessionsById` while persisted
 * `Interview` rows store overall score and serialized JSON final report in `feedback`
 * on completion, avoiding unnecessary schema migrations under `ddl-auto=validate`.
 */
@Service
public class InterviewService {

    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_ABANDONED = "ABANDONED";

    private final InterviewTaxonomy taxonomy;
    private final InterviewRepository interviewRepository;
    private final CareerContextService careerContextService;
    private final InterviewAiService interviewAiService;
    private final ObjectMapper objectMapper;
    private final Map<UUID, InterviewSessionState> sessionsById = new ConcurrentHashMap<>();

    public InterviewService(
        InterviewTaxonomy taxonomy,
        InterviewRepository interviewRepository,
        CareerContextService careerContextService,
        InterviewAiService interviewAiService,
        ObjectMapper objectMapper
    ) {
        this.taxonomy = taxonomy;
        this.interviewRepository = interviewRepository;
        this.careerContextService = careerContextService;
        this.interviewAiService = interviewAiService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public InterviewSessionResponse startInterview(User authenticatedUser, StartInterviewRequest request) {
        requireUser(authenticatedUser);

        String type = taxonomy.normalizeType(request.getType());
        String targetRole = taxonomy.normalizeRole(request.getTargetRole());
        int totalQuestions = taxonomy.validateQuestionCount(request.getQuestionCount());

        RagUserContext userContext = buildInterviewUserContext(authenticatedUser, type, targetRole);

        AiQuestionResponse firstQuestionAi = interviewAiService.generateQuestion(
            AiQuestionRequest.builder()
                .interviewType(type)
                .targetRole(targetRole)
                .questionNumber(1)
                .totalQuestions(totalQuestions)
                .previousQuestions(List.of())
                .previousAnswers(List.of())
                .userContext(userContext)
                .build()
        );

        Interview entity = Interview.builder()
            .user(authenticatedUser)
            .interviewType(type)
            .score(null)
            .feedback(null)
            .build();
        Interview saved = interviewRepository.save(entity);

        UUID interviewId = saved.getId() != null ? saved.getId() : UUID.randomUUID();
        OffsetDateTime createdAt = saved.getCreatedAt() != null
            ? saved.getCreatedAt()
            : OffsetDateTime.now(ZoneOffset.UTC);

        InterviewQuestionDto firstQuestion = toQuestionDto(1, firstQuestionAi);
        InterviewSessionState state = new InterviewSessionState(
            interviewId,
            authenticatedUser.getId(),
            type,
            targetRole,
            totalQuestions,
            createdAt,
            userContext
        );
        state.questions.add(
            QuestionRecord.fromQuestion(firstQuestion)
        );

        sessionsById.put(interviewId, state);

        return InterviewSessionResponse.builder()
            .interviewId(interviewId)
            .type(type)
            .targetRole(targetRole)
            .status(STATUS_IN_PROGRESS)
            .currentQuestionNumber(1)
            .totalQuestions(totalQuestions)
            .currentQuestion(firstQuestion)
            .questions(toQaItems(state.questions))
            .createdAt(createdAt)
            .build();
    }

    public InterviewAnswerResponse submitAnswer(
        User authenticatedUser,
        UUID interviewId,
        SubmitAnswerRequest request
    ) {
        requireUser(authenticatedUser);
        InterviewSessionState state = requireOwnedSession(authenticatedUser.getId(), interviewId);

        String cleanedAnswer = request.getAnswer().trim();
        synchronized (state.lock) {
            if (!STATUS_IN_PROGRESS.equals(state.status)) {
                throw new InvalidInterviewStateException("Interview is already completed or closed");
            }
            if (state.questions.isEmpty()) {
                throw new InvalidInterviewStateException("No active interview question found");
            }

            QuestionRecord currentRecord = state.questions.get(state.questions.size() - 1);
            if (currentRecord.answer != null) {
                throw new InvalidInterviewStateException("Current question has already been answered");
            }

            AiEvaluateResponse evalAi = interviewAiService.evaluateAnswer(
                AiEvaluateRequest.builder()
                    .interviewType(state.type)
                    .targetRole(state.targetRole)
                    .question(currentRecord.question)
                    .answer(cleanedAnswer)
                    .topic(currentRecord.topic)
                    .expectedAreas(currentRecord.expectedAreas)
                    .userContext(state.userContext)
                    .build()
            );

            AnswerEvaluationDto evaluation = AnswerEvaluationDto.builder()
                .score(clampScore(evalAi.getScore()))
                .strengths(nonEmptyList(evalAi.getStrengths(), List.of("Clear attempt")))
                .weaknesses(nonEmptyList(evalAi.getWeaknesses(), List.of("Expand on concrete details")))
                .feedback(evalAi.getFeedback().trim())
                .improvement(
                    evalAi.getImprovement() != null && !evalAi.getImprovement().isBlank()
                        ? evalAi.getImprovement().trim()
                        : "Add specific examples and trade-offs."
                )
                .build();

            currentRecord.answer = cleanedAnswer;
            currentRecord.evaluation = evaluation;

            int answeredNumber = currentRecord.questionNumber;
            boolean hasMore = answeredNumber < state.totalQuestions;
            InterviewQuestionDto nextQuestion = null;

            if (hasMore) {
                int nextNumber = answeredNumber + 1;
                List<String> prevQuestions = state.questions.stream().map(q -> q.question).toList();
                List<String> prevAnswers = state.questions.stream()
                    .map(q -> q.answer != null ? q.answer : "")
                    .toList();

                AiQuestionResponse nextAi = interviewAiService.generateQuestion(
                    AiQuestionRequest.builder()
                        .interviewType(state.type)
                        .targetRole(state.targetRole)
                        .questionNumber(nextNumber)
                        .totalQuestions(state.totalQuestions)
                        .previousQuestions(prevQuestions)
                        .previousAnswers(prevAnswers)
                        .userContext(state.userContext)
                        .build()
                );

                nextQuestion = toQuestionDto(nextNumber, nextAi);
                state.questions.add(QuestionRecord.fromQuestion(nextQuestion));
            }

            return InterviewAnswerResponse.builder()
                .interviewId(interviewId)
                .status(state.status)
                .answeredQuestionNumber(answeredNumber)
                .totalQuestions(state.totalQuestions)
                .hasMoreQuestions(hasMore)
                .evaluation(evaluation)
                .nextQuestion(nextQuestion)
                .build();
        }
    }

    @Transactional
    public InterviewReportResponse finishInterview(User authenticatedUser, UUID interviewId) {
        requireUser(authenticatedUser);
        InterviewSessionState state = requireOwnedSession(authenticatedUser.getId(), interviewId);

        synchronized (state.lock) {
            if (STATUS_COMPLETED.equals(state.status) && state.completedReport != null) {
                return state.completedReport;
            }
            if (!STATUS_IN_PROGRESS.equals(state.status)) {
                throw new InvalidInterviewStateException("Interview is closed");
            }

            List<QuestionRecord> answered = state.questions.stream()
                .filter(q -> q.answer != null && q.evaluation != null)
                .toList();

            List<AiQaEvaluationInput> evalInputs = answered.stream()
                .map(q -> AiQaEvaluationInput.builder()
                    .question(q.question)
                    .topic(q.topic)
                    .score(q.evaluation.getScore())
                    .strengths(q.evaluation.getStrengths())
                    .weaknesses(q.evaluation.getWeaknesses())
                    .build())
                .toList();

            int overallScore;
            List<String> strengths;
            List<String> weaknesses;
            List<String> recommendations;

            if (answered.isEmpty()) {
                overallScore = 0;
                strengths = List.of("Started targeted interview practice");
                weaknesses = List.of("No questions were answered in this session");
                recommendations = List.of(
                    "Answer at least one question to receive personalized score breakdowns and feedback."
                );
            } else {
                overallScore = (int) Math.round(
                    answered.stream().mapToInt(q -> q.evaluation.getScore()).average().orElse(0.0)
                );
                overallScore = clampScore(overallScore);

                AiFinalReportResponse reportAi = interviewAiService.generateFinalReport(
                    AiFinalReportRequest.builder()
                        .interviewType(state.type)
                        .targetRole(state.targetRole)
                        .qaEvaluations(evalInputs)
                        .userContext(state.userContext)
                        .build()
                );

                strengths = nonEmptyList(reportAi.getStrengths(), List.of("Completed structured practice"));
                weaknesses = nonEmptyList(reportAi.getWeaknesses(), List.of("Deepen concrete technical examples"));
                recommendations = nonEmptyList(
                    reportAi.getRecommendations(),
                    List.of("Review core concepts and practice timed responses.")
                );
            }

            OffsetDateTime completedAt = OffsetDateTime.now(ZoneOffset.UTC);
            String performanceLevel = taxonomy.classifyPerformanceLevel(overallScore);
            state.status = STATUS_COMPLETED;
            state.completedAt = completedAt;

            InterviewReportResponse report = InterviewReportResponse.builder()
                .interviewId(interviewId)
                .type(state.type)
                .targetRole(state.targetRole)
                .status(STATUS_COMPLETED)
                .questionCount(state.totalQuestions)
                .overallScore(overallScore)
                .performanceLevel(performanceLevel)
                .strengths(strengths)
                .weaknesses(weaknesses)
                .recommendations(recommendations)
                .questions(toQaItems(state.questions))
                .createdAt(state.createdAt)
                .completedAt(completedAt)
                .build();

            state.completedReport = report;
            persistCompletedInterview(authenticatedUser.getId(), interviewId, report);
            return report;
        }
    }

    @Transactional(readOnly = true)
    public List<InterviewHistoryItemDto> getInterviews(User authenticatedUser) {
        requireUser(authenticatedUser);
        UUID userId = authenticatedUser.getId();

        Map<UUID, InterviewHistoryItemDto> itemsById = new LinkedHashMap<>();

        List<Interview> persisted = interviewRepository.findByUserIdOrderByCreatedAtDesc(userId);
        if (persisted != null) {
            for (Interview row : persisted) {
                InterviewSessionState active = sessionsById.get(row.getId());
                if (active != null) {
                    itemsById.put(row.getId(), toHistoryItem(active));
                } else {
                    itemsById.put(row.getId(), toHistoryItemFromEntity(row));
                }
            }
        }

        // Include any in-memory session whose entity lookup wasn't returned in mocked/stubbed stores.
        sessionsById.values().stream()
            .filter(session -> session.userId.equals(userId))
            .filter(session -> !itemsById.containsKey(session.interviewId))
            .forEach(session -> itemsById.put(session.interviewId, toHistoryItem(session)));

        return itemsById.values().stream()
            .sorted((a, b) -> {
                OffsetDateTime ta = a.getCreatedAt();
                OffsetDateTime tb = b.getCreatedAt();
                if (ta == null && tb == null) return 0;
                if (ta == null) return 1;
                if (tb == null) return -1;
                return tb.compareTo(ta);
            })
            .toList();
    }

    @Transactional(readOnly = true)
    public InterviewReportResponse getInterview(User authenticatedUser, UUID interviewId) {
        requireUser(authenticatedUser);
        UUID userId = authenticatedUser.getId();

        InterviewSessionState active = sessionsById.get(interviewId);
        if (active != null) {
            if (!active.userId.equals(userId)) {
                throw new ResourceNotFoundException("Interview not found");
            }
            if (active.completedReport != null) {
                return active.completedReport;
            }
            return InterviewReportResponse.builder()
                .interviewId(active.interviewId)
                .type(active.type)
                .targetRole(active.targetRole)
                .status(active.status)
                .questionCount(active.totalQuestions)
                .overallScore(0)
                .performanceLevel(taxonomy.classifyPerformanceLevel(0))
                .strengths(List.of())
                .weaknesses(List.of())
                .recommendations(List.of())
                .questions(toQaItems(active.questions))
                .createdAt(active.createdAt)
                .completedAt(active.completedAt)
                .build();
        }

        Interview entity = interviewRepository.findByIdAndUserId(interviewId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Interview not found"));
        return parsePersistedReport(entity);
    }

    private void persistCompletedInterview(UUID userId, UUID interviewId, InterviewReportResponse report) {
        interviewRepository.findByIdAndUserId(interviewId, userId).ifPresent(entity -> {
            entity.setScore(BigDecimal.valueOf(report.getOverallScore()));
            try {
                entity.setFeedback(objectMapper.writeValueAsString(report));
            } catch (Exception ex) {
                entity.setFeedback(
                    "Role: " + report.getTargetRole()
                        + " | Level: " + report.getPerformanceLevel()
                        + " | Recommendations: " + String.join("; ", report.getRecommendations())
                );
            }
            interviewRepository.save(entity);
        });
    }

    private InterviewReportResponse parsePersistedReport(Interview entity) {
        String rawFeedback = entity.getFeedback();
        if (rawFeedback != null && rawFeedback.trim().startsWith("{")) {
            try {
                return objectMapper.readValue(rawFeedback, InterviewReportResponse.class);
            } catch (Exception ignored) {
                // Fallback below for legacy/plain-text feedback rows.
            }
        }
        int score = entity.getScore() != null ? entity.getScore().intValue() : 0;
        String status = entity.getScore() != null ? STATUS_COMPLETED : STATUS_IN_PROGRESS;
        return InterviewReportResponse.builder()
            .interviewId(entity.getId())
            .type(entity.getInterviewType())
            .targetRole("Software Engineer")
            .status(status)
            .questionCount(0)
            .overallScore(score)
            .performanceLevel(taxonomy.classifyPerformanceLevel(score))
            .strengths(List.of())
            .weaknesses(List.of())
            .recommendations(rawFeedback != null && !rawFeedback.isBlank() ? List.of(rawFeedback) : List.of())
            .questions(List.of())
            .createdAt(entity.getCreatedAt())
            .completedAt(entity.getScore() != null ? entity.getCreatedAt() : null)
            .build();
    }

    private InterviewHistoryItemDto toHistoryItem(InterviewSessionState state) {
        Integer score = state.completedReport != null ? state.completedReport.getOverallScore() : null;
        String level = state.completedReport != null ? state.completedReport.getPerformanceLevel() : null;
        return InterviewHistoryItemDto.builder()
            .interviewId(state.interviewId)
            .type(state.type)
            .targetRole(state.targetRole)
            .status(state.status)
            .overallScore(score)
            .performanceLevel(level)
            .questionCount(state.totalQuestions)
            .createdAt(state.createdAt)
            .completedAt(state.completedAt)
            .build();
    }

    private InterviewHistoryItemDto toHistoryItemFromEntity(Interview entity) {
        InterviewReportResponse parsed = parsePersistedReport(entity);
        boolean completed = entity.getScore() != null;
        return InterviewHistoryItemDto.builder()
            .interviewId(entity.getId())
            .type(parsed.getType())
            .targetRole(parsed.getTargetRole())
            .status(completed ? STATUS_COMPLETED : STATUS_IN_PROGRESS)
            .overallScore(completed ? parsed.getOverallScore() : null)
            .performanceLevel(completed ? parsed.getPerformanceLevel() : null)
            .questionCount(parsed.getQuestionCount())
            .createdAt(entity.getCreatedAt())
            .completedAt(parsed.getCompletedAt())
            .build();
    }

    private RagUserContext buildInterviewUserContext(User user, String type, String targetRole) {
        CareerContextService.ContextBundle bundle =
            careerContextService.buildRelevantContext(user, targetRole + " " + type + " interview");
        return bundle.userContext();
    }

    private InterviewSessionState requireOwnedSession(UUID userId, UUID interviewId) {
        InterviewSessionState state = sessionsById.get(interviewId);
        if (state == null || !state.userId.equals(userId)) {
            throw new ResourceNotFoundException("Interview session not found");
        }
        return state;
    }

    private void requireUser(User user) {
        if (user == null || user.getId() == null) {
            throw new InvalidCredentialsException("Unauthorized");
        }
    }

    private InterviewQuestionDto toQuestionDto(int number, AiQuestionResponse ai) {
        return InterviewQuestionDto.builder()
            .questionNumber(number)
            .question(ai.getQuestion().trim())
            .difficulty(ai.getDifficulty() != null ? ai.getDifficulty().trim().toUpperCase() : "MEDIUM")
            .topic(ai.getTopic() != null && !ai.getTopic().isBlank() ? ai.getTopic().trim() : "General")
            .expectedAreas(ai.getExpectedAreas() != null ? ai.getExpectedAreas() : List.of())
            .build();
    }

    private List<InterviewQaItemDto> toQaItems(List<QuestionRecord> records) {
        return records.stream()
            .map(r -> InterviewQaItemDto.builder()
                .questionNumber(r.questionNumber)
                .question(r.question)
                .difficulty(r.difficulty)
                .topic(r.topic)
                .expectedAreas(r.expectedAreas)
                .answer(r.answer)
                .evaluation(r.evaluation)
                .build())
            .toList();
    }

    private int clampScore(Integer raw) {
        if (raw == null) return 0;
        return Math.max(0, Math.min(100, raw));
    }

    private List<String> nonEmptyList(List<String> list, List<String> fallback) {
        if (list == null || list.isEmpty()) {
            return fallback;
        }
        return list;
    }

    private static final class InterviewSessionState {
        private final Object lock = new Object();
        private final UUID interviewId;
        private final UUID userId;
        private final String type;
        private final String targetRole;
        private final int totalQuestions;
        private final OffsetDateTime createdAt;
        private final RagUserContext userContext;
        private final List<QuestionRecord> questions = new ArrayList<>();
        private String status = STATUS_IN_PROGRESS;
        private OffsetDateTime completedAt;
        private InterviewReportResponse completedReport;

        private InterviewSessionState(
            UUID interviewId,
            UUID userId,
            String type,
            String targetRole,
            int totalQuestions,
            OffsetDateTime createdAt,
            RagUserContext userContext
        ) {
            this.interviewId = interviewId;
            this.userId = userId;
            this.type = type;
            this.targetRole = targetRole;
            this.totalQuestions = totalQuestions;
            this.createdAt = createdAt;
            this.userContext = userContext;
        }
    }

    private static final class QuestionRecord {
        private final int questionNumber;
        private final String question;
        private final String difficulty;
        private final String topic;
        private final List<String> expectedAreas;
        private String answer;
        private AnswerEvaluationDto evaluation;

        private QuestionRecord(
            int questionNumber,
            String question,
            String difficulty,
            String topic,
            List<String> expectedAreas
        ) {
            this.questionNumber = questionNumber;
            this.question = question;
            this.difficulty = difficulty;
            this.topic = topic;
            this.expectedAreas = expectedAreas;
        }

        private static QuestionRecord fromQuestion(InterviewQuestionDto dto) {
            return new QuestionRecord(
                dto.getQuestionNumber(),
                dto.getQuestion(),
                dto.getDifficulty(),
                dto.getTopic(),
                dto.getExpectedAreas()
            );
        }
    }
}
