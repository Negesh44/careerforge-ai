package com.careerforge.backend.service;

import com.careerforge.backend.dto.ml.JobMatchRequest;
import com.careerforge.backend.dto.ml.JobMatchResponse;
import com.careerforge.backend.dto.ml.MlHealthResponse;
import com.careerforge.backend.dto.ml.PlacementPredictionRequest;
import com.careerforge.backend.dto.ml.PlacementPredictionResponse;
import com.careerforge.backend.exception.MlInvalidResponseException;
import com.careerforge.backend.exception.MlServiceUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Service
public class MlPredictionService {

    private static final Logger log = LoggerFactory.getLogger(MlPredictionService.class);
    private static final String ML_SERVICE_NAME = "CareerForge ML Service";

    private final RestClient mlRestClient;

    public MlPredictionService(RestClient mlRestClient) {
        this.mlRestClient = mlRestClient;
    }

    public PlacementPredictionResponse predictPlacementReadiness(PlacementPredictionRequest request) {
        log.info("ML placement readiness request started");
        try {
            PlacementPredictionResponse response = mlRestClient.post()
                .uri("/api/v1/predict/placement-readiness")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(PlacementPredictionResponse.class);

            if (!isValidPredictionResponse(response)) {
                log.warn("ML placement readiness request failed: incomplete response payload");
                throw new MlInvalidResponseException("Invalid response from ML prediction service");
            }

            log.info("ML placement readiness request succeeded (status={})", response.getStatus());
            return response;
        } catch (MlServiceUnavailableException | MlInvalidResponseException ex) {
            throw ex;
        } catch (ResourceAccessException ex) {
            log.warn("ML placement readiness request failed: service unreachable ({})", ex.getClass().getSimpleName());
            throw new MlServiceUnavailableException("ML prediction service is currently unavailable");
        } catch (RestClientResponseException ex) {
            int statusCode = ex.getStatusCode().value();
            log.warn("ML placement readiness request failed with HTTP status {}", statusCode);
            if (statusCode == HttpStatus.SERVICE_UNAVAILABLE.value()) {
                throw new MlServiceUnavailableException("ML prediction service is currently unavailable");
            }
            throw new MlInvalidResponseException("Invalid response from ML prediction service");
        } catch (RestClientException ex) {
            log.warn("ML placement readiness request failed: invalid response ({})", ex.getClass().getSimpleName());
            throw new MlInvalidResponseException("Invalid response from ML prediction service");
        }
    }

    public JobMatchResponse matchProfileToJob(String profileText, String jobDescription) {
        log.debug("ML job matching request started");
        try {
            JobMatchResponse response = mlRestClient.post()
                .uri("/api/v1/matching/job")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new JobMatchRequest(profileText, jobDescription))
                .retrieve()
                .body(JobMatchResponse.class);

            if (response == null
                || response.getSimilarityScore() == null
                || response.getMatchPercentage() == null) {
                log.warn("ML job matching request failed: incomplete response payload");
                throw new MlInvalidResponseException("Invalid response from ML prediction service");
            }

            return response;
        } catch (MlServiceUnavailableException | MlInvalidResponseException ex) {
            throw ex;
        } catch (ResourceAccessException ex) {
            log.warn("ML job matching request failed: service unreachable ({})", ex.getClass().getSimpleName());
            throw new MlServiceUnavailableException("ML prediction service is currently unavailable");
        } catch (RestClientResponseException ex) {
            int statusCode = ex.getStatusCode().value();
            log.warn("ML job matching request failed with HTTP status {}", statusCode);
            if (statusCode == HttpStatus.SERVICE_UNAVAILABLE.value()) {
                throw new MlServiceUnavailableException("ML prediction service is currently unavailable");
            }
            throw new MlInvalidResponseException("Invalid response from ML prediction service");
        } catch (RestClientException ex) {
            log.warn("ML job matching request failed: invalid response ({})", ex.getClass().getSimpleName());
            throw new MlInvalidResponseException("Invalid response from ML prediction service");
        }
    }

    public MlHealthResponse checkMlHealth() {
        try {
            MlHealthResponse response = mlRestClient.get()
                .uri("/health")
                .retrieve()
                .body(MlHealthResponse.class);

            if (response != null && "UP".equalsIgnoreCase(response.getStatus())) {
                return new MlHealthResponse("UP", ML_SERVICE_NAME);
            }
            return new MlHealthResponse("DOWN", ML_SERVICE_NAME);
        } catch (RestClientException ex) {
            log.warn("ML health check reported DOWN ({})", ex.getClass().getSimpleName());
            return new MlHealthResponse("DOWN", ML_SERVICE_NAME);
        }
    }

    private boolean isValidPredictionResponse(PlacementPredictionResponse response) {
        return response != null
            && response.getStatus() != null
            && !response.getStatus().isBlank()
            && response.getReadinessScore() != null
            && response.getConfidence() != null
            && response.getRecommendations() != null;
    }
}
