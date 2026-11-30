package com.ailearning.recommendationservice.entity;

import com.ailearning.recommendationservice.enums.RecommendationActionType;
import com.ailearning.recommendationservice.enums.RecommendationItemType;
import com.ailearning.recommendationservice.enums.RecommendationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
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
@Table(
        name = "recommendations",
        indexes = @Index(name = "idx_rec_user", columnList = "user_id")
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationEntity {

    @Id
    @Column(name = "id", length = 128)
    private String id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "recommendation_id", nullable = false, length = 128)
    private String recommendationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "item_type", nullable = false, length = 32)
    private RecommendationItemType itemType;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false, length = 32)
    private RecommendationActionType actionType;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "subject", length = 100)
    private String subject;

    @Column(name = "grade_level", length = 32)
    private String gradeLevel;

    @Column(name = "difficulty", length = 32)
    private String difficulty;

    @Column(name = "priority_score", nullable = false)
    private Double priorityScore;

    @Column(name = "rank_order", nullable = false)
    private Integer rankOrder;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private RecommendationStatus status = RecommendationStatus.ACTIVE;

    @Column(name = "payload_json", nullable = false, columnDefinition = "LONGTEXT")
    private String payloadJson;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    public void onSave() {
        if (this.id == null && this.userId != null && this.recommendationId != null) {
            this.id = this.userId + ":" + this.recommendationId;
        }
        if (this.status == null) {
            this.status = RecommendationStatus.ACTIVE;
        }
        this.updatedAt = Instant.now();
    }
}
