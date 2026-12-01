package com.careerforge.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.careerforge.backend.dto.ml.JobMatchResponse;
import com.careerforge.backend.dto.ml.MlHealthResponse;
import com.careerforge.backend.dto.ml.PlacementPredictionRequest;
import com.careerforge.backend.dto.ml.PlacementPredictionResponse;
import com.careerforge.backend.exception.MlInvalidResponseException;
import com.careerforge.backend.exception.MlServiceUnavailableException;
import java.io.IOException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class MlPredictionServiceTest {

    private MockRestServiceServer mockServer;
    private MlPredictionService mlPredictionService;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://localhost:8000");
        mockServer = MockRestServiceServer.bindTo(builder).build();
        mlPredictionService = new MlPredictionService(builder.build());
    }

    private PlacementPredictionRequest sampleRequest() {
        return PlacementPredictionRequest.builder()
            .cgpa(8.2)
            .attendancePercentage(88.0)
            .backlogs(0)
            .dsaProblemsSolved(180)
            .dsaEasySolved(90)
            .dsaMediumSolved(70)
            .dsaHardSolved(20)
            .dsaContestRating(1450)
            .projectsCount(4)
            .majorProjectsCount(2)
            .githubRepositories(12)
            .githubContributions(320)
            .mockInterviews(8)
            .averageInterviewScore(78.0)
            .aptitudeTestsTaken(15)
            .aptitudeAverageScore(76.0)
            .resumeAtsScore(82.0)
            .technicalSkillsCount(10)
            .certificationsCount(3)
            .internshipsCount(1)
            .communicationScore(80.0)
            .build();
    }

    @Test
    void predictPlacementReadiness_mapsValidFastApiResponse() {
        String responseJson = """
            {
              "status": "NEEDS_IMPROVEMENT",
              "readiness_score": 67.6,
              "confidence": 0.7913,
              "recommendations": [
                "Participate in timed coding contests to strengthen problem-solving speed and rating."
              ]
            }
            """;

        mockServer.expect(requestTo("http://localhost:8000/api/v1/predict/placement-readiness"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.attendance_percentage").value(88.0))
            .andExpect(jsonPath("$.dsa_problems_solved").value(180))
            .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

        PlacementPredictionResponse result = mlPredictionService.predictPlacementReadiness(sampleRequest());

        assertThat(result.getStatus()).isEqualTo("NEEDS_IMPROVEMENT");
        assertThat(result.getReadinessScore()).isEqualTo(67.6);
        assertThat(result.getConfidence()).isEqualTo(0.7913);
        assertThat(result.getRecommendations()).containsExactly(
            "Participate in timed coding contests to strengthen problem-solving speed and rating."
        );
        mockServer.verify();
    }

    @Test
    void predictPlacementReadiness_throwsUnavailableOn503() {
        mockServer.expect(requestTo("http://localhost:8000/api/v1/predict/placement-readiness"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withServiceUnavailable());

        assertThatThrownBy(() -> mlPredictionService.predictPlacementReadiness(sampleRequest()))
            .isInstanceOf(MlServiceUnavailableException.class)
            .hasMessage("ML prediction service is currently unavailable");
    }

    @Test
    void predictPlacementReadiness_throwsUnavailableOnConnectionFailure() {
        RestClient failingClient = RestClient.builder()
            .baseUrl("http://localhost:8000")
            .requestFactory((uri, httpMethod) -> {
                throw new IOException("Connection refused");
            })
            .build();
        MlPredictionService failingService = new MlPredictionService(failingClient);

        assertThatThrownBy(() -> failingService.predictPlacementReadiness(sampleRequest()))
            .isInstanceOf(MlServiceUnavailableException.class)
            .hasMessage("ML prediction service is currently unavailable");
    }

    @Test
    void predictPlacementReadiness_throwsInvalidResponseOn500() {
        mockServer.expect(requestTo("http://localhost:8000/api/v1/predict/placement-readiness"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withServerError());

        assertThatThrownBy(() -> mlPredictionService.predictPlacementReadiness(sampleRequest()))
            .isInstanceOf(MlInvalidResponseException.class)
            .hasMessage("Invalid response from ML prediction service");
    }

    @Test
    void predictPlacementReadiness_throwsInvalidResponseOnIncompletePayload() {
        mockServer.expect(requestTo("http://localhost:8000/api/v1/predict/placement-readiness"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withSuccess("{\"status\":\"PLACEMENT_READY\"}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> mlPredictionService.predictPlacementReadiness(sampleRequest()))
            .isInstanceOf(MlInvalidResponseException.class)
            .hasMessage("Invalid response from ML prediction service");
    }

    @Test
    void checkMlHealth_returnsUpWhenFastApiHealthy() {
        mockServer.expect(requestTo("http://localhost:8000/health"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess("{\"status\":\"UP\",\"service\":\"CareerForge ML Service\"}", MediaType.APPLICATION_JSON));

        MlHealthResponse health = mlPredictionService.checkMlHealth();

        assertThat(health.getStatus()).isEqualTo("UP");
        assertThat(health.getService()).isEqualTo("CareerForge ML Service");
    }

    @Test
    void checkMlHealth_returnsDownWhenFastApiUnavailable() {
        mockServer.expect(requestTo("http://localhost:8000/health"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withServiceUnavailable());

        MlHealthResponse health = mlPredictionService.checkMlHealth();

        assertThat(health.getStatus()).isEqualTo("DOWN");
        assertThat(health.getService()).isEqualTo("CareerForge ML Service");
    }

    @Test
    void matchProfileToJob_mapsValidResponseAndHandlesErrors() {
        mockServer.expect(requestTo("http://localhost:8000/api/v1/matching/job"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(jsonPath("$.profile_text").value("Java Spring Boot"))
            .andExpect(jsonPath("$.job_description").value("Java Backend Engineer"))
            .andRespond(withSuccess("{\"similarity_score\":0.84,\"match_percentage\":84.0}", MediaType.APPLICATION_JSON));

        JobMatchResponse match = mlPredictionService.matchProfileToJob("Java Spring Boot", "Java Backend Engineer");
        assertThat(match.getSimilarityScore()).isEqualTo(0.84);
        assertThat(match.getMatchPercentage()).isEqualTo(84.0);
        mockServer.verify();
    }
}
