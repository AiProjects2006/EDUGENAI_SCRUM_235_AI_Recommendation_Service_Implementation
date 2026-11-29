package com.ailearning.recommendationservice.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActivityCompletedEvent {

    @NotNull(message = "User ID is required")
    private Long userId;

    private Long activityId;
    private Long moduleId;
    private Long courseId;
    private String subjectName;
    private Double scorePercentage;
    private String source;
}
