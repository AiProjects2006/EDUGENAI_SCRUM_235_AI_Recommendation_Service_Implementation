package com.ailearning.recommendationservice;

import com.ailearning.recommendationservice.client.PersonalizedRecommendationToolClient;
import com.ailearning.recommendationservice.config.RecommendationProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class AiRecommendationServiceApplicationTests {

    @Autowired
    private RecommendationProperties properties;

    @Autowired
    private PersonalizedRecommendationToolClient toolClient;

    @Test
    void contextLoadsAndPropertiesBindDefaults() {
        assertThat(properties.getTool().getBaseUrl()).isEqualTo("http://localhost:8001");
        assertThat(properties.getCache().getTtlSeconds()).isEqualTo(900L);
        assertThat(properties.getNotification().getBaseUrl()).isEqualTo("http://localhost:8085");
        assertThat(toolClient).isNotNull();
    }
}
