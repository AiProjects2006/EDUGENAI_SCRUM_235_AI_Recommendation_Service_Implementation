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
public class RecommendationToolOutputDto {

    private Long userId;
    private String generatedAt;
    private String mascotTip;
    private StudentLearningProfileDto profile;
    private LearningProfileAnalysisDto analysis;
    @Builder.Default
    private List<RecommendationCandidateDto> recommendations = List.of();
    @Builder.Default
    private List<RecommendationCandidateDto> recommendedCourses = List.of();
    @Builder.Default
    private List<RecommendationCandidateDto> recommendedActivities = List.of();
    @Builder.Default
    private List<RecommendationCandidateDto> studyTips = List.of();
    @Builder.Default
    private Map<String, String> sourceHealth = Map.of();
}
