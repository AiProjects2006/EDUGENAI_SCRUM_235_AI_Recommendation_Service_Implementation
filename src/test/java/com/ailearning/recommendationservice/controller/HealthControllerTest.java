package com.ailearning.recommendationservice.controller;

import com.ailearning.recommendationservice.client.PersonalizedRecommendationToolClient;
import com.ailearning.recommendationservice.config.CorsConfig;
import com.ailearning.recommendationservice.service.RecommendationCacheService;
import com.ailearning.recommendationservice.service.RecommendationPersistenceService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = HealthController.class)
@Import(CorsConfig.class)
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RecommendationPersistenceService persistenceService;

    @MockitoBean
    private RecommendationCacheService cacheService;

    @MockitoBean
    private PersonalizedRecommendationToolClient toolClient;

    @Test
    void healthReturnsUpWhenAllDependenciesHealthy() throws Exception {
        when(persistenceService.isDatabaseHealthy()).thenReturn(true);
        when(cacheService.isRedisHealthy()).thenReturn(true);
        when(toolClient.isToolHealthy()).thenReturn(true);

        mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("ai-recommendation-service"))
                .andExpect(jsonPath("$.recommendationDb").value("UP"))
                .andExpect(jsonPath("$.redisCache").value("UP"))
                .andExpect(jsonPath("$.recommendationTool").value("UP"));
    }

    @Test
    void healthReturnsDegradedAndRootInfoReportsComponents() throws Exception {
        when(persistenceService.isDatabaseHealthy()).thenReturn(true);
        when(cacheService.isRedisHealthy()).thenReturn(false);
        when(toolClient.isToolHealthy()).thenReturn(false);

        mockMvc.perform(get("/api/v1/recommendations/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DEGRADED"))
                .andExpect(jsonPath("$.recommendationDb").value("UP"))
                .andExpect(jsonPath("$.redisCache").value("DOWN"))
                .andExpect(jsonPath("$.recommendationTool").value("DOWN"));

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.service").value("ai-recommendation-service"))
                .andExpect(jsonPath("$.status").value("DEGRADED"))
                .andExpect(jsonPath("$.port").isNumber());
    }
}
