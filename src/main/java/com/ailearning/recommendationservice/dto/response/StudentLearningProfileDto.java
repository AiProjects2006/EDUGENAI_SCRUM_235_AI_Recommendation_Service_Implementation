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
public class StudentLearningProfileDto {

    private Long userId;
    @Builder.Default
    private String studentName = "Explorer";
    @Builder.Default
    private String gradeLevel = "Grade 4";
    @Builder.Default
    private String gradeEnum = "GRADE_4";
    @Builder.Default
    private String learningStyle = "INTERACTIVE";
    @Builder.Default
    private String difficultyPreference = "ADAPTIVE";
    @Builder.Default
    private List<Long> enrolledCourseIds = List.of();
    @Builder.Default
    private List<Long> completedCourseIds = List.of();
    @Builder.Default
    private List<Long> pendingCourseIds = List.of();
    @Builder.Default
    private Integer starsEarned = 0;
    @Builder.Default
    private Double averageScore = 0.0;
    @Builder.Default
    private Integer mapActivitiesDone = 0;
    @Builder.Default
    private Integer practiceActivitiesDone = 0;
    @Builder.Default
    private Integer currentStreakDays = 1;
    @Builder.Default
    private Map<String, SubjectLearningStatDto> subjectStats = Map.of();
    @Builder.Default
    private Map<String, Map<String, Object>> questionTypeStats = Map.of();
    @Builder.Default
    private List<String> earnedBadges = List.of();
    @Builder.Default
    private List<String> lockedBadges = List.of();
    @Builder.Default
    private List<Long> completedActivityIds = List.of();
    @Builder.Default
    private List<Long> lowScoreActivityIds = List.of();
    @Builder.Default
    private Map<String, Double> bestScoreByActivityId = Map.of();
}
