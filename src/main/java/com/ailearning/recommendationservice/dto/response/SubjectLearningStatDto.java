package com.ailearning.recommendationservice.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class SubjectLearningStatDto {

    private String subject;
    @Builder.Default
    private Double masteryPercentage = 0.0;
    @Builder.Default
    private Integer attemptCount = 0;
    @Builder.Default
    private Integer passedCount = 0;
    @Builder.Default
    private Double averageScore = 0.0;
    private Double lastScore;
    @Builder.Default
    private Integer totalTimeSpentMins = 0;
    @Builder.Default
    private String trend = "NOT_STARTED";
}
