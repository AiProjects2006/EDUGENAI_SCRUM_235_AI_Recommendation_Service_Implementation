package com.ailearning.recommendationservice.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class RecommendationCandidateDto {

    private String recommendationId;
    private String itemType;
    private String actionType;
    private String title;
    private String description;
    @Builder.Default
    private String subject = "General";
    @Builder.Default
    private String gradeLevel = "Grade 4";
    @Builder.Default
    private String difficulty = "MEDIUM";
    private String activityType;
    private Long courseId;
    private Long moduleId;
    private Long activityId;
    private String courseTitle;
    private String moduleTitle;
    @Builder.Default
    private String icon = "twemoji:sparkles";
    @Builder.Default
    private String targetPath = "/courses";
    @Builder.Default
    private Map<String, Object> navigationState = Map.of();
    @Builder.Default
    private String reason = "";
    @Builder.Default
    private List<String> tags = List.of();
    @Builder.Default
    private Double priorityScore = 0.0;
    @Builder.Default
    private Integer rank = 0;
    @Builder.Default
    private Map<String, Double> scoreBreakdown = Map.of();
}
