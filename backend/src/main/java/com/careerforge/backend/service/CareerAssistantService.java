package com.careerforge.backend.service;

import com.careerforge.backend.dto.career.CareerChatRequest;
import com.careerforge.backend.dto.career.CareerChatResponse;
import com.careerforge.backend.dto.career.CareerSourceDto;
import com.careerforge.backend.dto.career.ChatMessageDto;
import com.careerforge.backend.dto.ml.RagChatRequest;
import com.careerforge.backend.dto.ml.RagChatResponse;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.exception.InvalidCredentialsException;
import com.careerforge.backend.exception.MlInvalidResponseException;
import com.careerforge.backend.exception.MlServiceUnavailableException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Service
public class CareerAssistantService {

    private static final Logger log = LoggerFactory.getLogger(CareerAssistantService.class);
    private static final int MAX_HISTORY_TURNS = 10;

    private final RestClient ragRestClient;
    private final CareerContextService careerContextService;
    private final int defaultTopK;

    public CareerAssistantService(
        @Qualifier("ragRestClient") RestClient ragRestClient,
        CareerContextService careerContextService,
        @Value("${rag.service.default-top-k:5}") int defaultTopK
    ) {
        this.ragRestClient = ragRestClient;
        this.careerContextService = careerContextService;
        this.defaultTopK = defaultTopK;
    }

    public CareerChatResponse chat(User authenticatedUser, CareerChatRequest request) {
        if (authenticatedUser == null || authenticatedUser.getId() == null) {
            throw new InvalidCredentialsException("Unauthorized");
        }

        String trimmedMessage = request.getMessage().trim();
        int topK = request.getTopK() != null ? request.getTopK() : defaultTopK;
        List<ChatMessageDto> safeHistory = sanitizeHistory(request.getHistory());

        CareerContextService.ContextBundle contextBundle =
            careerContextService.buildRelevantContext(authenticatedUser, trimmedMessage);

        RagChatRequest ragPayload = RagChatRequest.builder()
            .message(trimmedMessage)
            .topK(topK)
            .history(safeHistory)
            .userContext(contextBundle.userContext())
            .build();

        log.info("Career assistant RAG request started (contextItems={})", contextBundle.contextLabels().size());

        try {
            RagChatResponse ragResponse = ragRestClient.post()
                .uri("/api/v1/career/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .body(ragPayload)
                .retrieve()
                .body(RagChatResponse.class);

            if (ragResponse == null || ragResponse.getAnswer() == null || ragResponse.getAnswer().isBlank()) {
                log.warn("Career assistant RAG request returned empty answer payload");
                throw new MlInvalidResponseException("Invalid response from Career Assistant RAG service");
            }

            List<CareerSourceDto> sources = ragResponse.getSources() != null ? ragResponse.getSources() : List.of();
            return CareerChatResponse.builder()
                .answer(ragResponse.getAnswer().trim())
                .sources(sources)
                .grounded(!sources.isEmpty() || !contextBundle.contextLabels().isEmpty())
                .userContextUsed(contextBundle.contextLabels())
                .build();
        } catch (MlServiceUnavailableException | MlInvalidResponseException ex) {
            throw ex;
        } catch (ResourceAccessException ex) {
            log.warn("Career assistant RAG service unreachable: {}", ex.getClass().getSimpleName());
            throw new MlServiceUnavailableException("Career Assistant service is currently unavailable");
        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            log.warn("Career assistant RAG request failed with HTTP status {}", status);
            if (status == HttpStatus.SERVICE_UNAVAILABLE.value()) {
                throw new MlServiceUnavailableException(
                    "Career Assistant service or LLM provider is currently unavailable"
                );
            }
            throw new MlInvalidResponseException("Career Assistant RAG service returned an error response");
        } catch (RestClientException ex) {
            log.warn("Career assistant RAG request failed: {}", ex.getClass().getSimpleName());
            throw new MlInvalidResponseException("Invalid response from Career Assistant RAG service");
        }
    }

    private List<ChatMessageDto> sanitizeHistory(List<ChatMessageDto> history) {
        if (history == null || history.isEmpty()) {
            return List.of();
        }
        int fromIndex = Math.max(0, history.size() - MAX_HISTORY_TURNS);
        return history.subList(fromIndex, history.size()).stream()
            .filter(turn -> turn.getRole() != null && turn.getContent() != null && !turn.getContent().isBlank())
            .map(turn -> ChatMessageDto.builder()
                .role(turn.getRole().trim().toLowerCase())
                .content(turn.getContent().trim())
                .build())
            .toList();
    }
}
