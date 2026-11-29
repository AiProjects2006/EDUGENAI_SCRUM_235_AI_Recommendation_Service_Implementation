package com.ailearning.recommendationservice.dto.request;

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
public class ClientContextPayload {

    private String studentName;
    private String email;
    private String gradeLevel;
    private String learningStyle;
    private String difficultyLevel;
    private List<String> preferredSubjects;
    private Integer starsEarned;
    private Double averageScore;
    private Integer mapActivitiesDone;
    private Integer practiceActivitiesDone;
    private Integer currentStreakDays;
    private Map<String, Object> subjectProgress;
    private Map<String, Object> completedMapActivities;
    private List<Map<String, Object>> recentScores;
    private List<Map<String, Object>> badges;
    private List<Map<String, Object>> enrollments;
    private List<Map<String, Object>> courses;
    private List<Map<String, Object>> modules;
    private List<Map<String, Object>> activities;
    private Double lastScorePercentage;
    private String lastSubject;
    private Long lastModuleId;
    private String lastModuleTitle;
    @Builder.Default
    private Boolean forceRefresh = Boolean.FALSE;
}
