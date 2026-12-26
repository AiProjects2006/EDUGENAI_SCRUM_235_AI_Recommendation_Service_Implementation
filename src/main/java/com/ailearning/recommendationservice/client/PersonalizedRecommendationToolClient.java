package com.ailearning.recommendationservice.client;

import com.ailearning.recommendationservice.config.RecommendationProperties;
import com.ailearning.recommendationservice.dto.request.ClientContextPayload;
import com.ailearning.recommendationservice.dto.response.RecommendationToolOutputDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;

@Slf4j
@Component
public class PersonalizedRecommendationToolClient {

    private final RestClient restClient;
    private final RecommendationToolFallbackFactory fallbackFactory;
    private final String baseUrl;

    public PersonalizedRecommendationToolClient(
            @Qualifier("recommendationToolRestClientBuilder") RestClient.Builder restClientBuilder,
            RecommendationProperties properties,
            RecommendationToolFallbackFactory fallbackFactory
    ) {
        String rawUrl = properties.getTool().getBaseUrl();
        this.baseUrl = (rawUrl == null || rawUrl.isBlank())
                ? "http://localhost:8001"
                : rawUrl.replaceAll("/+$", "");
        this.restClient = restClientBuilder.baseUrl(this.baseUrl).build();
        this.fallbackFactory = fallbackFactory;
    }

    public RecommendationToolOutputDto generateRecommendations(
            Long userId,
            ClientContextPayload clientContext,
            String authorizationHeader
    ) {
        return generateWithOutcome(userId, clientContext, authorizationHeader).output();
    }

    public ToolCallOutcome generateWithOutcome(
            Long userId,
            ClientContextPayload clientContext,
            String authorizationHeader
    ) {
        ClientContextPayload payload = clientContext != null ? clientContext : new ClientContextPayload();
        try {
            RestClient.RequestBodySpec requestSpec = restClient.post()
                    .uri("/api/v1/recommendations/user/{userId}/generate", userId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON);

            if (authorizationHeader != null && !authorizationHeader.isBlank()) {
                requestSpec.header("Authorization", authorizationHeader);
            }

            RecommendationToolOutputDto response = requestSpec
                    .body(payload)
                    .retrieve()
                    .body(RecommendationToolOutputDto.class);

            if (response == null || response.getUserId() == null) {
                String msg = "Empty or malformed response from Personalized Recommendation Tool";
                log.warn("{} for userId={}", msg, userId);
                return new ToolCallOutcome(
                        fallbackFactory.buildFallback(userId, clientContext, msg),
                        true,
                        msg
                );
            }
            return new ToolCallOutcome(response, false, null);
        } catch (RestClientResponseException ex) {
            String msg = "HTTP " + ex.getStatusCode().value() + " from Personalized Recommendation Tool";
            log.warn("{} for userId={} at {}: {}", msg, userId, baseUrl, ex.getMessage());
            return new ToolCallOutcome(
                    fallbackFactory.buildFallback(userId, clientContext, msg),
                    true,
                    msg
            );
        } catch (RestClientException ex) {
            String msg = "Personalized Recommendation Tool unreachable: " + ex.getMessage();
            log.warn("{} for userId={} at {}", msg, userId, baseUrl);
            return new ToolCallOutcome(
                    fallbackFactory.buildFallback(userId, clientContext, msg),
                    true,
                    msg
            );
        }
    }

    public boolean isToolHealthy() {
        try {
            Map<String, Object> body = restClient.get()
                    .uri("/health")
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            if (body == null) {
                return false;
            }
            Object status = body.get("status");
            return status != null && "UP".equalsIgnoreCase(String.valueOf(status));
        } catch (RestClientException ex) {
            log.debug("Personalized Recommendation Tool health check failed at {}: {}", baseUrl, ex.getMessage());
            return false;
        }
    }

    public record ToolCallOutcome(
            RecommendationToolOutputDto output,
            boolean fallbackUsed,
            String fallbackReason
    ) {
    }
}
