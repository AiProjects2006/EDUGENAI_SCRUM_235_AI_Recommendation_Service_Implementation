package com.ailearning.recommendationservice.repository;

import com.ailearning.recommendationservice.entity.RecommendationEntity;
import com.ailearning.recommendationservice.entity.RecommendationFeedbackEntity;
import com.ailearning.recommendationservice.entity.StudentLearningProfileEntity;
import com.ailearning.recommendationservice.enums.FeedbackAction;
import com.ailearning.recommendationservice.enums.RecommendationActionType;
import com.ailearning.recommendationservice.enums.RecommendationItemType;
import com.ailearning.recommendationservice.enums.RecommendationStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class RecommendationRepositoryTest {

    @Autowired
    private StudentLearningProfileRepository profileRepository;

    @Autowired
    private RecommendationRepository recommendationRepository;

    @Autowired
    private RecommendationFeedbackRepository feedbackRepository;

    @Test
    void savesAndQueriesProfilesRecommendationsAndFeedback() {
        StudentLearningProfileEntity profile = StudentLearningProfileEntity.builder()
                .userId(42L)
                .studentName("Nethmi Perera")
                .gradeLevel("Grade 4")
                .learningStyle("VISUAL")
                .difficultyPreference("ADAPTIVE")
                .performanceTier("DEVELOPING")
                .recommendedDifficulty("MEDIUM")
                .averageScore(45.0)
                .starsEarned(25)
                .profileJson("{\"userId\":42}")
                .analysisJson("{\"weakSubjects\":[\"Mathematics\"]}")
                .mascotTip("Try Half & Quarter Quiz next!")
                .build();
        profileRepository.saveAndFlush(profile);

        RecommendationEntity active = RecommendationEntity.builder()
                .userId(42L)
                .recommendationId("map-activity-301")
                .itemType(RecommendationItemType.ACTIVITY)
                .actionType(RecommendationActionType.RETRY_MAP)
                .title("Half & Quarter Quiz")
                .subject("Mathematics")
                .gradeLevel("Grade 4")
                .difficulty("MEDIUM")
                .priorityScore(96.0)
                .rankOrder(1)
                .status(RecommendationStatus.ACTIVE)
                .payloadJson("{\"recommendationId\":\"map-activity-301\"}")
                .build();

        RecommendationEntity dismissed = RecommendationEntity.builder()
                .userId(42L)
                .recommendationId("course-102")
                .itemType(RecommendationItemType.COURSE)
                .actionType(RecommendationActionType.ENROLL)
                .title("Digital Tools")
                .subject("ICT")
                .gradeLevel("Grade 4")
                .difficulty("EASY")
                .priorityScore(59.0)
                .rankOrder(2)
                .status(RecommendationStatus.DISMISSED)
                .payloadJson("{\"recommendationId\":\"course-102\"}")
                .build();

        recommendationRepository.saveAllAndFlush(List.of(active, dismissed));

        RecommendationFeedbackEntity feedback = RecommendationFeedbackEntity.builder()
                .userId(42L)
                .recommendationId("course-102")
                .action(FeedbackAction.DISMISSED)
                .rating(3)
                .comment("Already practiced")
                .build();
        feedbackRepository.saveAndFlush(feedback);

        assertThat(profileRepository.findById(42L)).isPresent();
        assertThat(recommendationRepository.findByUserIdAndStatusNotOrderByRankOrderAsc(
                42L, RecommendationStatus.DISMISSED))
                .extracting(RecommendationEntity::getRecommendationId)
                .containsExactly("map-activity-301");
        assertThat(recommendationRepository.findRecommendationIdsByUserIdAndStatus(
                42L, RecommendationStatus.DISMISSED))
                .containsExactly("course-102");
        assertThat(feedbackRepository.findByUserIdOrderByCreatedAtDesc(42L))
                .singleElement()
                .satisfies(fb -> assertThat(fb.getFeedbackId()).isNotBlank());
    }
}
