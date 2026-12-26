package com.ailearning.recommendationservice.repository;

import com.ailearning.recommendationservice.entity.RecommendationEntity;
import com.ailearning.recommendationservice.enums.RecommendationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RecommendationRepository extends JpaRepository<RecommendationEntity, String> {

    List<RecommendationEntity> findByUserIdOrderByRankOrderAsc(Long userId);

    List<RecommendationEntity> findByUserIdAndStatusNotOrderByRankOrderAsc(
            Long userId,
            RecommendationStatus status
    );

    @Query("select r.recommendationId from RecommendationEntity r where r.userId = :userId and r.status = :status")
    List<String> findRecommendationIdsByUserIdAndStatus(
            @Param("userId") Long userId,
            @Param("status") RecommendationStatus status
    );

    Optional<RecommendationEntity> findByUserIdAndRecommendationId(Long userId, String recommendationId);

    Optional<RecommendationEntity> findFirstByRecommendationId(String recommendationId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from RecommendationEntity r where r.userId = :userId and r.status <> :status")
    void deleteByUserIdAndStatusNot(
            @Param("userId") Long userId,
            @Param("status") RecommendationStatus status
    );
}
