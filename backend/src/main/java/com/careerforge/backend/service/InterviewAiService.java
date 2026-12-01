package com.careerforge.backend.service;

import com.careerforge.backend.dto.ml.AiEvaluateRequest;
import com.careerforge.backend.dto.ml.AiEvaluateResponse;
import com.careerforge.backend.dto.ml.AiFinalReportRequest;
import com.careerforge.backend.dto.ml.AiFinalReportResponse;
import com.careerforge.backend.dto.ml.AiQuestionRequest;
import com.careerforge.backend.dto.ml.AiQuestionResponse;
import com.careerforge.backend.exception.MlInvalidResponseException;
import com.careerforge.backend.exception.MlServiceUnavailableException;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Service
public class InterviewAiService {

    private static final Logger log = LoggerFactory.getLogger(InterviewAiService.class);

    private final RestClient aiRestClient;

    public InterviewAiService(@Qualifier("ragRestClient") RestClient aiRestClient) {
        this.aiRestClient = aiRestClient;
    }

    public AiQuestionResponse generateQuestion(AiQuestionRequest request) {
        AiQuestionResponse response = executeAiCall(
            "generateQuestion",
            () -> aiRestClient.post()
                .uri("/api/v1/interview/question")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(AiQuestionResponse.class)
        );
        if (response == null || response.getQuestion() == null || response.getQuestion().isBlank()) {
            throw new MlInvalidResponseException("AI service returned an invalid interview question");
        }
        return response;
    }

    public AiEvaluateResponse evaluateAnswer(AiEvaluateRequest request) {
        AiEvaluateResponse response = executeAiCall(
            "evaluateAnswer",
            () -> aiRestClient.post()
                .uri("/api/v1/interview/evaluate")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(AiEvaluateResponse.class)
        );
        if (response == null
            || response.getScore() == null
            || response.getFeedback() == null
            || response.getFeedback().isBlank()) {
            throw new MlInvalidResponseException("AI service returned an invalid answer evaluation");
        }
        return response;
    }

    public AiFinalReportResponse generateFinalReport(AiFinalReportRequest request) {
        AiFinalReportResponse response = executeAiCall(
            "generateFinalReport",
            () -> aiRestClient.post()
                .uri("/api/v1/interview/final-report")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(AiFinalReportResponse.class)
        );
        if (response == null || response.getOverallScore() == null) {
            throw new MlInvalidResponseException("AI service returned an invalid final interview report");
        }
        return response;
    }

    private <T> T executeAiCall(String operation, Supplier<T> call) {
        try {
            return call.get();
        } catch (MlServiceUnavailableException | MlInvalidResponseException ex) {
            throw ex;
        } catch (ResourceAccessException ex) {
            log.warn("AI interview {} failed: service unreachable ({})", operation, ex.getClass().getSimpleName());
            throw new MlServiceUnavailableException("AI interview service is currently unavailable");
        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            log.warn("AI interview {} failed with HTTP status {}", operation, status);
            if (status == HttpStatus.SERVICE_UNAVAILABLE.value()) {
                throw new MlServiceUnavailableException(
                    "AI interview service or LLM provider is currently unavailable"
                );
            }
            if (status == HttpStatus.TOO_MANY_REQUESTS.value()) {
                throw new MlServiceUnavailableException(
                    "AI interview service is temporarily rate-limited. Please try again shortly."
                );
            }
            throw new MlInvalidResponseException("AI interview service returned an invalid response");
        } catch (RestClientException ex) {
            log.warn("AI interview {} failed: {}", operation, ex.getClass().getSimpleName());
            throw new MlInvalidResponseException("AI interview service returned an invalid response");
        }
    }
}
