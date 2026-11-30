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
public class RecommendationBundleResponse {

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
    @Builder.Default
    private Boolean cacheHit = Boolean.FALSE;
    @Builder.Default
    private String storageBackend = "mysql";
    @Builder.Default
    private Boolean fallbackMode = Boolean.FALSE;

    public static RecommendationBundleResponse fromToolOutput(
            RecommendationToolOutputDto output,
            boolean cacheHit,
            String storageBackend,
            boolean fallbackMode
    ) {
        return RecommendationBundleResponse.builder()
                .userId(output.getUserId())
                .generatedAt(output.getGeneratedAt())
                .mascotTip(output.getMascotTip())
                .profile(output.getProfile())
                .analysis(output.getAnalysis())
                .recommendations(output.getRecommendations())
                .recommendedCourses(output.getRecommendedCourses())
                .recommendedActivities(output.getRecommendedActivities())
                .studyTips(output.getStudyTips())
                .sourceHealth(output.getSourceHealth())
                .cacheHit(cacheHit)
                .storageBackend(storageBackend)
                .fallbackMode(fallbackMode)
                .build();
    }
}
