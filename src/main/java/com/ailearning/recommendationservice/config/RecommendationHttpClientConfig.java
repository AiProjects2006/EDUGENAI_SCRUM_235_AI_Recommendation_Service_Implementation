package com.ailearning.recommendationservice.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Configuration
public class RecommendationHttpClientConfig {

    @Bean("recommendationToolRestClientBuilder")
    public RestClient.Builder recommendationToolRestClientBuilder(RecommendationProperties properties) {
        RecommendationProperties.ToolProperties tool = properties.getTool();
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(Math.max(500, tool.getConnectTimeoutMs())));
        requestFactory.setReadTimeout(Duration.ofMillis(Math.max(1000, tool.getReadTimeoutMs())));

        String baseUrl = tool.getBaseUrl() == null ? "http://localhost:8001" : tool.getBaseUrl().replaceAll("/+$", "");
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory);
    }
}
