package com.ailearning.recommendationservice.dto.response;

import com.ailearning.recommendationservice.enums.FeedbackAction;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeedbackResponse {

    private String status;
    private String recommendationId;
    private FeedbackAction action;
    private Long userId;
}
