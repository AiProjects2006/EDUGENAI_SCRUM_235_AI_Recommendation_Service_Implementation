package com.ailearning.recommendationservice.service;

import com.ailearning.recommendationservice.dto.request.RecommendationFeedbackRequest;
import com.ailearning.recommendationservice.dto.response.LearningProfileAnalysisDto;
import com.ailearning.recommendationservice.dto.response.RecommendationBundleResponse;
import com.ailearning.recommendationservice.dto.response.RecommendationCandidateDto;
import com.ailearning.recommendationservice.dto.response.RecommendationToolOutputDto;
import com.ailearning.recommendationservice.dto.response.SavedProfileResponse;
import com.ailearning.recommendationservice.dto.response.StudentLearningProfileDto;
import com.ailearning.recommendationservice.entity.RecommendationEntity;
import com.ailearning.recommendationservice.entity.RecommendationFeedbackEntity;
import com.ailearning.recommendationservice.entity.StudentLearningProfileEntity;
import com.ailearning.recommendationservice.enums.FeedbackAction;
import com.ailearning.recommendationservice.enums.RecommendationActionType;
import com.ailearning.recommendationservice.enums.RecommendationItemType;
import com.ailearning.recommendationservice.enums.RecommendationStatus;
import com.ailearning.recommendationservice.repository.RecommendationFeedbackRepository;
import com.ailearning.recommendationservice.repository.RecommendationRepository;
import com.ailearning.recommendationservice.repository.StudentLearningProfileRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecommendationPersistenceService {

    private static final String STORAGE_BACKEND = "mysql";

    private final StudentLearningProfileRepository profileRepository;
    private final RecommendationRepository recommendationRepository;
    private final RecommendationFeedbackRepository feedbackRepository;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public Set<String> getDismissedRecommendationIds(Long userId) {
        if (userId == null) {
            return Set.of();
        }
        return new LinkedHashSet<>(
                recommendationRepository.findRecommendationIdsByUserIdAndStatus(
                        userId,
                        RecommendationStatus.DISMISSED
                )
        );
    }

    @Transactional
    public void saveBundle(RecommendationToolOutputDto bundle) {
        if (bundle == null || bundle.getUserId() == null) {
            return;
        }
        Long userId = bundle.getUserId();
        StudentLearningProfileDto profile = bundle.getProfile() != null
                ? bundle.getProfile()
                : StudentLearningProfileDto.builder().userId(userId).build();
        LearningProfileAnalysisDto analysis = bundle.getAnalysis() != null
                ? bundle.getAnalysis()
                : new LearningProfileAnalysisDto();

        StudentLearningProfileEntity profileEntity = profileRepository.findById(userId)
                .orElseGet(StudentLearningProfileEntity::new);
        profileEntity.setUserId(userId);
        profileEntity.setStudentName(profile.getStudentName());
        profileEntity.setGradeLevel(profile.getGradeLevel());
        profileEntity.setLearningStyle(profile.getLearningStyle());
        profileEntity.setDifficultyPreference(profile.getDifficultyPreference());
        profileEntity.setPerformanceTier(analysis.getPerformanceTier());
        profileEntity.setRecommendedDifficulty(analysis.getRecommendedDifficulty());
        profileEntity.setAverageScore(profile.getAverageScore());
        profileEntity.setStarsEarned(profile.getStarsEarned());
        profileEntity.setProfileJson(toJson(profile));
        profileEntity.setAnalysisJson(toJson(analysis));
        profileEntity.setMascotTip(bundle.getMascotTip());
        profileRepository.saveAndFlush(profileEntity);

        Set<String> dismissedIds = new HashSet<>(
                recommendationRepository.findRecommendationIdsByUserIdAndStatus(
                        userId,
                        RecommendationStatus.DISMISSED
                )
        );

        recommendationRepository.deleteByUserIdAndStatusNot(userId, RecommendationStatus.DISMISSED);

        List<RecommendationCandidateDto> candidates = bundle.getRecommendations() != null
                ? bundle.getRecommendations()
                : List.of();
        List<RecommendationEntity> entitiesToSave = new ArrayList<>(candidates.size());

        for (RecommendationCandidateDto item : candidates) {
            if (item == null || item.getRecommendationId() == null
                    || dismissedIds.contains(item.getRecommendationId())) {
                continue;
            }
            RecommendationItemType itemType = parseEnum(
                    RecommendationItemType.class, item.getItemType(), RecommendationItemType.COURSE
            );
            RecommendationActionType actionType = parseEnum(
                    RecommendationActionType.class, item.getActionType(), RecommendationActionType.ENROLL
            );

            entitiesToSave.add(RecommendationEntity.builder()
                    .id(userId + ":" + item.getRecommendationId())
                    .userId(userId)
                    .recommendationId(item.getRecommendationId())
                    .itemType(itemType)
                    .actionType(actionType)
                    .title(item.getTitle() != null ? item.getTitle() : item.getRecommendationId())
                    .subject(item.getSubject())
                    .gradeLevel(item.getGradeLevel())
                    .difficulty(item.getDifficulty())
                    .priorityScore(item.getPriorityScore() != null ? item.getPriorityScore() : 0.0)
                    .rankOrder(item.getRank() != null ? item.getRank() : entitiesToSave.size() + 1)
                    .status(RecommendationStatus.ACTIVE)
                    .payloadJson(toJson(item))
                    .build());
        }

        if (!entitiesToSave.isEmpty()) {
            recommendationRepository.saveAllAndFlush(entitiesToSave);
        }
    }

    @Transactional(readOnly = true)
    public Optional<SavedProfileResponse> getSavedProfile(Long userId) {
        if (userId == null) {
            return Optional.empty();
        }
        return profileRepository.findById(userId).map(entity -> SavedProfileResponse.builder()
                .userId(userId)
                .profile(fromJson(entity.getProfileJson(), StudentLearningProfileDto.class))
                .analysis(fromJson(entity.getAnalysisJson(), LearningProfileAnalysisDto.class))
                .mascotTip(entity.getMascotTip())
                .updatedAt(entity.getUpdatedAt() != null ? entity.getUpdatedAt().toString() : null)
                .storageBackend(STORAGE_BACKEND)
                .build());
    }

    @Transactional(readOnly = true)
    public List<RecommendationCandidateDto> getActiveRecommendations(Long userId) {
        if (userId == null) {
            return List.of();
        }
        return recommendationRepository.findByUserIdAndStatusNotOrderByRankOrderAsc(
                        userId,
                        RecommendationStatus.DISMISSED
                )
                .stream()
                .map(entity -> fromJson(entity.getPayloadJson(), RecommendationCandidateDto.class))
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<RecommendationBundleResponse> getSavedBundle(Long userId) {
        return getSavedProfile(userId).map(savedProfile -> {
            List<RecommendationCandidateDto> active = getActiveRecommendations(userId);
            List<RecommendationCandidateDto> courses = active.stream()
                    .filter(r -> "COURSE".equalsIgnoreCase(r.getItemType()))
                    .limit(6)
                    .toList();
            List<RecommendationCandidateDto> activities = active.stream()
                    .filter(r -> "ACTIVITY".equalsIgnoreCase(r.getItemType())
                            || "AI_PRACTICE".equalsIgnoreCase(r.getItemType()))
                    .limit(8)
                    .toList();
            List<RecommendationCandidateDto> studyTips = active.stream()
                    .filter(r -> "STUDY_TIP".equalsIgnoreCase(r.getItemType()))
                    .limit(4)
                    .toList();

            return RecommendationBundleResponse.builder()
                    .userId(userId)
                    .generatedAt(savedProfile.getUpdatedAt())
                    .mascotTip(savedProfile.getMascotTip())
                    .profile(savedProfile.getProfile())
                    .analysis(savedProfile.getAnalysis())
                    .recommendations(active)
                    .recommendedCourses(courses)
                    .recommendedActivities(activities)
                    .studyTips(studyTips)
                    .sourceHealth(Map.of("recommendationDb", "ok"))
                    .cacheHit(false)
                    .storageBackend(STORAGE_BACKEND)
                    .fallbackMode(false)
                    .build();
        });
    }

    @Transactional
    public Optional<Long> recordFeedback(
            String recommendationId,
            RecommendationFeedbackRequest request,
            Long userId
    ) {
        if (recommendationId == null || recommendationId.isBlank() || request == null || request.getAction() == null) {
            return Optional.ofNullable(userId);
        }

        Optional<RecommendationEntity> targetOpt = userId != null
                ? recommendationRepository.findByUserIdAndRecommendationId(userId, recommendationId)
                : recommendationRepository.findFirstByRecommendationId(recommendationId);

        Long resolvedUserId = userId != null
                ? userId
                : targetOpt.map(RecommendationEntity::getUserId).orElse(null);

        targetOpt.ifPresent(entity -> {
            if (entity.getStatus() != RecommendationStatus.DISMISSED) {
                entity.setStatus(mapFeedbackToStatus(request.getAction()));
                recommendationRepository.save(entity);
            }
        });

        RecommendationFeedbackEntity feedback = RecommendationFeedbackEntity.builder()
                .userId(resolvedUserId)
                .recommendationId(recommendationId)
                .action(request.getAction())
                .rating(request.getRating())
                .comment(request.getComment())
                .build();
        feedbackRepository.save(feedback);

        return Optional.ofNullable(resolvedUserId);
    }

    @Transactional(readOnly = true)
    public List<RecommendationFeedbackEntity> getFeedbackHistory(Long userId) {
        if (userId == null) {
            return List.of();
        }
        return feedbackRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public boolean isDatabaseHealthy() {
        try {
            profileRepository.count();
            return true;
        } catch (DataAccessException ex) {
            log.warn("Recommendation DB health check failed: {}", ex.getMessage());
            return false;
        }
    }

    private static RecommendationStatus mapFeedbackToStatus(FeedbackAction action) {
        return RecommendationStatus.valueOf(action.name());
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> enumType, String raw, E fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Enum.valueOf(enumType, raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize JSON payload for persistence", ex);
        }
    }

    private <T> T fromJson(String raw, Class<T> targetType) {
        try {
            return objectMapper.readValue(raw, targetType);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to deserialize persisted JSON into " + targetType.getSimpleName(), ex);
        }
    }
}
