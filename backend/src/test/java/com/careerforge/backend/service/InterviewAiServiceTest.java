package com.careerforge.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.careerforge.backend.dto.ml.AiEvaluateRequest;
import com.careerforge.backend.dto.ml.AiEvaluateResponse;
import com.careerforge.backend.dto.ml.AiFinalReportRequest;
import com.careerforge.backend.dto.ml.AiFinalReportResponse;
import com.careerforge.backend.dto.ml.AiQuestionRequest;
import com.careerforge.backend.dto.ml.AiQuestionResponse;
import com.careerforge.backend.exception.MlInvalidResponseException;
import com.careerforge.backend.exception.MlServiceUnavailableException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class InterviewAiServiceTest {

    private MockRestServiceServer mockServer;
    private InterviewAiService interviewAiService;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://localhost:8000");
        mockServer = MockRestServiceServer.bindTo(builder).build();
        interviewAiService = new InterviewAiService(builder.build());
    }

    @Test
    void generateEvaluateAndFinalReport_parseCleanJson() {
        mockServer.expect(requestTo("http://localhost:8000/api/v1/interview/question"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withSuccess(
                """
                {"question":"Explain REST idempotency.","difficulty":"MEDIUM","topic":"REST APIs","expectedAreas":["PUT vs POST"]}
                """,
                MediaType.APPLICATION_JSON
            ));
        mockServer.expect(requestTo("http://localhost:8000/api/v1/interview/evaluate"))
            .andRespond(withSuccess(
                """
                {"score":84,"strengths":["Good PUT example"],"weaknesses":["Omitted DELETE"],"feedback":"Strong answer.","improvement":"Mention DELETE."}
                """,
                MediaType.APPLICATION_JSON
            ));
        mockServer.expect(requestTo("http://localhost:8000/api/v1/interview/final-report"))
            .andRespond(withSuccess(
                """
                {"overallScore":84,"strengths":["REST basics"],"weaknesses":["HTTP methods"],"recommendations":["Practice HTTP semantics"]}
                """,
                MediaType.APPLICATION_JSON
            ));

        AiQuestionResponse q = interviewAiService.generateQuestion(
            AiQuestionRequest.builder()
                .interviewType("TECHNICAL")
                .targetRole("Software Engineer")
                .questionNumber(1)
                .totalQuestions(5)
                .build()
        );
        assertThat(q.getQuestion()).contains("idempotency");

        AiEvaluateResponse e = interviewAiService.evaluateAnswer(
            AiEvaluateRequest.builder()
                .interviewType("TECHNICAL")
                .targetRole("Software Engineer")
                .question("Explain REST idempotency.")
                .answer("PUT repeated updates produce the same resource state.")
                .build()
        );
        assertThat(e.getScore()).isEqualTo(84);

        AiFinalReportResponse r = interviewAiService.generateFinalReport(
            AiFinalReportRequest.builder()
                .interviewType("TECHNICAL")
                .targetRole("Software Engineer")
                .qaEvaluations(List.of())
                .build()
        );
        assertThat(r.getOverallScore()).isEqualTo(84);
        mockServer.verify();
    }

    @Test
    void serviceUnavailableAndRateLimits_mapTo503Exception() {
        mockServer.expect(requestTo("http://localhost:8000/api/v1/interview/question"))
            .andRespond(withServiceUnavailable());

        assertThatThrownBy(() -> interviewAiService.generateQuestion(
            AiQuestionRequest.builder().interviewType("HR").targetRole("Software Engineer").questionNumber(1).totalQuestions(5).build()
        )).isInstanceOf(MlServiceUnavailableException.class);

        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8000/api/v1/interview/question"))
            .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertThatThrownBy(() -> interviewAiService.generateQuestion(
            AiQuestionRequest.builder().interviewType("HR").targetRole("Software Engineer").questionNumber(1).totalQuestions(5).build()
        )).isInstanceOf(MlServiceUnavailableException.class)
            .hasMessageContaining("rate-limited");
    }

    @Test
    void malformedResponse_mapsToInvalidResponseException() {
        mockServer.expect(requestTo("http://localhost:8000/api/v1/interview/question"))
            .andRespond(withSuccess("{\"question\":\"   \"}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> interviewAiService.generateQuestion(
            AiQuestionRequest.builder().interviewType("HR").targetRole("Software Engineer").questionNumber(1).totalQuestions(5).build()
        )).isInstanceOf(MlInvalidResponseException.class);
    }
}
