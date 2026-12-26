package com.ailearning.recommendationservice.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
@EnableConfigurationProperties(RecommendationProperties.class)
public class CorsConfig implements WebMvcConfigurer {

    private final RecommendationProperties properties;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        String[] patterns = (properties.getCors() != null
                && properties.getCors().getAllowedOriginPatterns() != null
                && properties.getCors().getAllowedOriginPatterns().length > 0)
                ? properties.getCors().getAllowedOriginPatterns()
                : new String[]{"http://localhost:*", "http://127.0.0.1:*"};

        registry.addMapping("/**")
                .allowedOriginPatterns(patterns)
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders("Authorization", "Content-Type")
                .allowCredentials(true)
                .maxAge(3600L);
    }
}
