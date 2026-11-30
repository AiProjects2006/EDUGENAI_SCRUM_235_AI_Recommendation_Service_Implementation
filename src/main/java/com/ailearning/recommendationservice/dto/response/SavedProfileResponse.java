package com.ailearning.recommendationservice.dto.response;

import com.ailearning.recommendationservice.dto.response.LearningProfileAnalysisDto;
import com.ailearning.recommendationservice.dto.response.StudentLearningProfileDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SavedProfileResponse {

    private Long userId;
    private StudentLearningProfileDto profile;
    private LearningProfileAnalysisDto analysis;
    private String mascotTip;
    private String updatedAt;
    @Builder.Default
    private String storageBackend = "mysql";
}
