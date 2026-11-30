package com.ailearning.recommendationservice.controller;

import com.ailearning.recommendationservice.client.PersonalizedRecommendationToolClient;
import com.ailearning.recommendationservice.dto.response.HealthStatusResponse;
import com.ailearning.recommendationservice.service.RecommendationCacheService;
import com.ailearning.recommendationservice.service.RecommendationPersistenceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@Tag(name = "Health", description = "Service info and downstream dependency health checks")
public class HealthController {

    private static final String SERVICE_NAME = "ai-recommendation-service";

    private final RecommendationPersistenceService persistenceService;
    private final RecommendationCacheService cacheService;
    private final PersonalizedRecommendationToolClient toolClient;

    @Value("${server.port:8089}")
    private int serverPort;

    @Operation(summary = "Root service metadata")
    @GetMapping("/")
    public ResponseEntity<Map<String, Object>> serviceInfo() {
        HealthStatusResponse health = buildHealthSnapshot();
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("service", SERVICE_NAME);
        info.put("status", health.getStatus());
        info.put("port", serverPort);
        info.put("recommendationDb", health.getRecommendationDb());
        info.put("redisCache", health.getRedisCache());
        info.put("recommendationTool", health.getRecommendationTool());
        return ResponseEntity.ok(info);
    }

    @Operation(summary = "Check service, Recommendation DB, Redis, and Personalized Recommendation Tool health")
    @GetMapping({"/health", "/api/v1/recommendations/health"})
    public ResponseEntity<HealthStatusResponse> health() {
        return ResponseEntity.ok(buildHealthSnapshot());
    }

    private HealthStatusResponse buildHealthSnapshot() {
        boolean dbUp = persistenceService.isDatabaseHealthy();
        boolean redisUp = cacheService.isRedisHealthy();
        boolean toolUp = toolClient.isToolHealthy();

        String overallStatus = (dbUp && redisUp && toolUp) ? "UP" : "DEGRADED";
        return HealthStatusResponse.builder()
                .status(overallStatus)
                .service(SERVICE_NAME)
                .recommendationDb(toState(dbUp))
                .redisCache(toState(redisUp))
                .recommendationTool(toState(toolUp))
                .build();
    }

    private String toState(boolean healthy) {
        return healthy ? "UP" : "DOWN";
    }
}
