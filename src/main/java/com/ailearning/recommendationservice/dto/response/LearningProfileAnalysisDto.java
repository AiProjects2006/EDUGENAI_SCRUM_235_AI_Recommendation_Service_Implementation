package com.ailearning.recommendationservice.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class LearningProfileAnalysisDto {

    @Builder.Default
    private String performanceTier = "STARTER";
    @Builder.Default
    private String recommendedDifficulty = "MEDIUM";
    @Builder.Default
    private List<String> strongSubjects = List.of();
    @Builder.Default
    private List<String> weakSubjects = List.of();
    @Builder.Default
    private List<String> untouchedSubjects = List.of();
    @Builder.Default
    private List<String> preferredQuestionTypes = List.of();
    @Builder.Default
    private List<BadgeOpportunityDto> badgeOpportunities = List.of();
    @Builder.Default
    private String insightHeadline = "";
    @Builder.Default
    private List<String> analysisNotes = List.of();
}
