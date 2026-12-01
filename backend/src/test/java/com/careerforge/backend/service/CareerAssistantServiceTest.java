package com.careerforge.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.careerforge.backend.dto.career.CareerChatRequest;
import com.careerforge.backend.dto.career.CareerChatResponse;
import com.careerforge.backend.dto.career.ChatMessageDto;
import com.careerforge.backend.dto.ml.RagUserContext;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.exception.MlInvalidResponseException;
import com.careerforge.backend.exception.MlServiceUnavailableException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class CareerAssistantServiceTest {

    private MockRestServiceServer mockServer;
    private CareerContextService careerContextService;
    private CareerAssistantService careerAssistantService;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://localhost:8000");
        mockServer = MockRestServiceServer.bindTo(builder).build();
        careerContextService = mock(CareerContextService.class);
        careerAssistantService = new CareerAssistantService(builder.build(), careerContextService, 5);
    }

    @Test
    void chat_returnsGroundedAnswerAndSources() {
        User user = User.builder().id(UUID.randomUUID()).name("Asha").email("asha@example.com").build();
        when(careerContextService.buildRelevantContext(eq(user), any())).thenReturn(
            new CareerContextService.ContextBundle(
                RagUserContext.builder().dsaReadinessScore(64).weakDsaTopics(List.of("Graphs")).build(),
                List.of("DSA Analytics")
            )
        );

        mockServer.expect(requestTo("http://localhost:8000/api/v1/career/chat"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withSuccess(
                """
                {
                  "answer": "Focus on BFS and DFS graph traversals based on your weak topics.",
                  "sources": [
                    {
                      "document": "dsa/graphs.md",
                      "topic": "Graphs",
                      "category": "DSA",
                      "source": "DSA / Graphs",
                      "score": 0.87
                    }
                  ]
                }
                """,
                MediaType.APPLICATION_JSON
            ));

        CareerChatRequest request = CareerChatRequest.builder()
            .message("How should I improve graphs?")
            .history(List.of(ChatMessageDto.builder().role("user").content("Hi").build()))
            .build();

        CareerChatResponse response = careerAssistantService.chat(user, request);
        assertThat(response.getAnswer()).contains("BFS and DFS");
        assertThat(response.isGrounded()).isTrue();
        assertThat(response.getSources()).hasSize(1);
        assertThat(response.getUserContextUsed()).containsExactly("DSA Analytics");
        mockServer.verify();
    }

    @Test
    void chat_mapsServiceUnavailableTo503Exception() {
        User user = User.builder().id(UUID.randomUUID()).name("Asha").email("asha@example.com").build();
        when(careerContextService.buildRelevantContext(eq(user), any()))
            .thenReturn(new CareerContextService.ContextBundle(null, List.of()));

        mockServer.expect(requestTo("http://localhost:8000/api/v1/career/chat"))
            .andRespond(withServiceUnavailable());

        CareerChatRequest request = CareerChatRequest.builder().message("Resume tips?").build();

        assertThatThrownBy(() -> careerAssistantService.chat(user, request))
            .isInstanceOf(MlServiceUnavailableException.class);
        mockServer.verify();
    }

    @Test
    void chat_rejectsBlankRagAnswerWithInvalidResponse() {
        User user = User.builder().id(UUID.randomUUID()).name("Asha").email("asha@example.com").build();
        when(careerContextService.buildRelevantContext(eq(user), any()))
            .thenReturn(new CareerContextService.ContextBundle(null, List.of()));

        mockServer.expect(requestTo("http://localhost:8000/api/v1/career/chat"))
            .andRespond(withSuccess("{\"answer\":\"   \",\"sources\":[]}", MediaType.APPLICATION_JSON));

        CareerChatRequest request = CareerChatRequest.builder().message("Resume tips?").build();

        assertThatThrownBy(() -> careerAssistantService.chat(user, request))
            .isInstanceOf(MlInvalidResponseException.class);
        mockServer.verify();
    }
}
