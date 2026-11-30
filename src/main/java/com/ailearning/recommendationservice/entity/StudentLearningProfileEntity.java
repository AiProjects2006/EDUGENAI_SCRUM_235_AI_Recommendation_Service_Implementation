package com.ailearning.recommendationservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "student_learning_profiles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StudentLearningProfileEntity {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "student_name", length = 160)
    private String studentName;

    @Column(name = "grade_level", length = 32)
    private String gradeLevel;

    @Column(name = "learning_style", length = 64)
    private String learningStyle;

    @Column(name = "difficulty_preference", length = 32)
    private String difficultyPreference;

    @Column(name = "performance_tier", length = 32)
    private String performanceTier;

    @Column(name = "recommended_difficulty", length = 32)
    private String recommendedDifficulty;

    @Column(name = "average_score")
    private Double averageScore;

    @Column(name = "stars_earned")
    private Integer starsEarned;

    @Column(name = "profile_json", nullable = false, columnDefinition = "LONGTEXT")
    private String profileJson;

    @Column(name = "analysis_json", nullable = false, columnDefinition = "LONGTEXT")
    private String analysisJson;

    @Column(name = "mascot_tip", columnDefinition = "TEXT")
    private String mascotTip;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    public void touchTimestamp() {
        this.updatedAt = Instant.now();
    }
}
