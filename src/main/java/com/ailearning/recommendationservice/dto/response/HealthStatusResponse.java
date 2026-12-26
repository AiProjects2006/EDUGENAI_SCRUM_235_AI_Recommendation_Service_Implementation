package com.ailearning.recommendationservice.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HealthStatusResponse {

    private String status;
    private String service;
    private String recommendationDb;
    private String redisCache;
    private String recommendationTool;
}
