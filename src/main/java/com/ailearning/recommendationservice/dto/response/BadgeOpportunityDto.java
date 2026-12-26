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
public class BadgeOpportunityDto {

    private String badgeId;
    private String badgeName;
    private String icon;
    private String requirement;
    private String progressText;
    @Builder.Default
    private Double urgency = 0.5;
}
