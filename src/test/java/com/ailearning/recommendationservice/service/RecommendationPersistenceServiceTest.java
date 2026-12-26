package com.ailearning.recommendationservice.service;

import com.ailearning.recommendationservice.dto.request.RecommendationFeedbackRequest;
import com.ailearning.recommendationservice.dto.response.LearningProfileAnalysisDto;
import com.ailearning.recommendationservice.dto.response.RecommendationBundleResponse;
import com.ailearning.recommendationservice.dto.response.RecommendationCandidateDto;
import com.ailearning.recommendationservice.dto.response.RecommendationToolOutputDto;
import com.ailearning.recommendationservice.dto.response.SavedProfileResponse;
import com.ailearning.recommendationservice.dto.response.StudentLearningProfileDto;
import com.ailearning.recommendationservice.entity.RecommendationFeedbackEntity;
import com.ailearning.recommendationservice.enums.FeedbackAction;
import com.ailearning.recommendationservice.repository.RecommendationFeedbackRepository;
import com.ailearning.recommendationservice.repository.RecommendationRepository;
import com.ailearning.recommendationservice.repository.StudentLearningProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class RecommendationPersistenceServiceTest {

    @Autowired
    private RecommendationPersistenceService persistenceService;

    @Autowired
    private StudentLearningProfileRepository profileRepository;

    @Autowired
    private RecommendationRepository recommendationRepository;

    @Autowired
    private RecommendationFeedbackRepository feedbackRepository;

    @BeforeEach
    void cleanTables() {
        feedbackRepository.deleteAll();
        recommendationRepository.deleteAll();
        profileRepository.deleteAll();
    }

    private RecommendationToolOutputDto sampleOutput(Long userId, double avgScore) {
        StudentLearningProfileDto profile = StudentLearningProfileDto.builder()
                .userId(userId)
                .studentName("Nethmi Perera")
                .gradeLevel("Grade 4")
                .gradeEnum("GRADE_4")
                .learningStyle("VISUAL")
                .difficultyPreference("ADAPTIVE")
                .averageScore(avgScore)
                .starsEarned(25)
                .build();

        LearningProfileAnalysisDto analysis = LearningProfileAnalysisDto.builder()
                .performanceTier("DEVELOPING")
                .recommendedDifficulty("MEDIUM")
                .weakSubjects(List.of("Mathematics"))
                .insightHeadline("Focus on Fractions Hotspot next!")
                .build();

        RecommendationCandidateDto act = RecommendationCandidateDto.builder()
                .recommendationId("map-activity-301")
                .itemType("ACTIVITY")
                .actionType("RETRY_MAP")
                .title("Half & Quarter Quiz")
                .description("Mathematics • MCQ")
                .subject("Mathematics")
                .gradeLevel("Grade 4")
                .difficulty("MEDIUM")
                .priorityScore(96.0)
                .rank(1)
                .build();

        RecommendationCandidateDto course = RecommendationCandidateDto.builder()
                .recommendationId("course-102")
                .itemType("COURSE")
                .actionType("ENROLL")
                .title("Digital Tools")
                .description("ICT • Grade 4")
                .subject("ICT")
                .gradeLevel("Grade 4")
                .difficulty("EASY")
                .courseId(102L)
                .priorityScore(59.0)
                .rank(2)
                .build();

        return RecommendationToolOutputDto.builder()
                .userId(userId)
                .generatedAt("2026-11-30T10:00:00Z")
                .mascotTip("Try Half & Quarter Quiz next!")
                .profile(profile)
                .analysis(analysis)
                .recommendations(List.of(act, course))
                .recommendedCourses(List.of(course))
                .recommendedActivities(List.of(act))
                .studyTips(List.of())
                .build();
    }

    @Test
    void savesBundlePreservesDismissalsAcrossRegenerationAndResolvesFeedbackUser() {
        persistenceService.saveBundle(sampleOutput(42L, 45.0));

        Optional<SavedProfileResponse> savedProfile = persistenceService.getSavedProfile(42L);
        assertThat(savedProfile).isPresent();
        assertThat(savedProfile.get().getProfile().getStudentName()).isEqualTo("Nethmi Perera");
        assertThat(savedProfile.get().getAnalysis().getWeakSubjects()).containsExactly("Mathematics");

        // Record DISMISSED feedback without explicit userId -> resolves from persisted entity
        Optional<Long> resolvedUid = persistenceService.recordFeedback(
                "course-102",
                RecommendationFeedbackRequest.builder()
                        .action(FeedbackAction.DISMISSED)
                        .rating(3)
                        .comment("Completed in class")
                        .build(),
                null
        );
        assertThat(resolvedUid).contains(42L);

        Set<String> dismissedIds = persistenceService.getDismissedRecommendationIds(42L);
        assertThat(dismissedIds).containsExactly("course-102");

        // Regenerate and re-save with updated averageScore -> DISMISSED row stays hidden and sticky
        persistenceService.saveBundle(sampleOutput(42L, 62.0));

        assertThat(persistenceService.getDismissedRecommendationIds(42L)).containsExactly("course-102");
        assertThat(persistenceService.getActiveRecommendations(42L))
                .extracting(RecommendationCandidateDto::getRecommendationId)
                .containsExactly("map-activity-301");

        // HELPFUL feedback afterwards does not revive a DISMISSED recommendation
        persistenceService.recordFeedback(
                "course-102",
                RecommendationFeedbackRequest.builder().action(FeedbackAction.HELPFUL).build(),
                42L
        );
        assertThat(persistenceService.getDismissedRecommendationIds(42L)).containsExactly("course-102");

        Optional<RecommendationBundleResponse> savedBundle = persistenceService.getSavedBundle(42L);
        assertThat(savedBundle).isPresent();
        assertThat(savedBundle.get().getProfile().getAverageScore()).isEqualTo(62.0);
        assertThat(savedBundle.get().getCacheHit()).isFalse();
        assertThat(savedBundle.get().getRecommendedActivities()).hasSize(1);
        assertThat(savedBundle.get().getRecommendedCourses()).isEmpty();

        List<RecommendationFeedbackEntity> history = persistenceService.getFeedbackHistory(42L);
        assertThat(history).hasSize(2);
        assertThat(persistenceService.isDatabaseHealthy()).isTrue();
    }
}
