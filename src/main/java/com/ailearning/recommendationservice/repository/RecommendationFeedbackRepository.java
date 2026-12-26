package com.ailearning.recommendationservice.repository;

import com.ailearning.recommendationservice.entity.RecommendationFeedbackEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RecommendationFeedbackRepository extends JpaRepository<RecommendationFeedbackEntity, String> {

    List<RecommendationFeedbackEntity> findByUserIdOrderByCreatedAtDesc(Long userId);
}
