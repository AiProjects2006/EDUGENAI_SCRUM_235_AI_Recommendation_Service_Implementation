package com.ailearning.recommendationservice.dto.request;

import com.ailearning.recommendationservice.enums.FeedbackAction;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecommendationFeedbackRequest {

    @NotNull(message = "Feedback action is required")
    private FeedbackAction action;

    @Min(1)
    @Max(5)
    private Integer rating;

    private String comment;
}
