package com.ailearning.recommendationservice.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "recommendation")
public class RecommendationProperties {

    private ToolProperties tool = new ToolProperties();
    private CacheProperties cache = new CacheProperties();
    private NotificationProperties notification = new NotificationProperties();
    private CorsProperties cors = new CorsProperties();

    @Getter
    @Setter
    public static class ToolProperties {
        private String baseUrl = "http://localhost:8001";
        private int connectTimeoutMs = 2500;
        private int readTimeoutMs = 8000;
    }

    @Getter
    @Setter
    public static class CacheProperties {
        private long ttlSeconds = 900L;
    }

    @Getter
    @Setter
    public static class NotificationProperties {
        private String baseUrl = "http://localhost:8085";
    }

    @Getter
    @Setter
    public static class CorsProperties {
        private String[] allowedOriginPatterns = new String[]{
                "http://localhost:*",
                "http://127.0.0.1:*"
        };
    }
}
