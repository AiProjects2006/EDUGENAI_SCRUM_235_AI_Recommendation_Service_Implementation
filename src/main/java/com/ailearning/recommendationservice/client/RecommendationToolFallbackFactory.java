package com.ailearning.recommendationservice.client;

import com.ailearning.recommendationservice.dto.request.ClientContextPayload;
import com.ailearning.recommendationservice.dto.response.BadgeOpportunityDto;
import com.ailearning.recommendationservice.dto.response.LearningProfileAnalysisDto;
import com.ailearning.recommendationservice.dto.response.RecommendationCandidateDto;
import com.ailearning.recommendationservice.dto.response.RecommendationToolOutputDto;
import com.ailearning.recommendationservice.dto.response.StudentLearningProfileDto;
import com.ailearning.recommendationservice.dto.response.SubjectLearningStatDto;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class RecommendationToolFallbackFactory {

    private static final Map<String, String> SUBJECT_ICONS = Map.of(
            "Mathematics", "twemoji:abacus",
            "ICT", "twemoji:laptop",
            "Environmental Studies", "twemoji:deciduous-tree",
            "English", "twemoji:open-book"
    );

    public RecommendationToolOutputDto buildFallback(
            Long userId,
            ClientContextPayload clientContext,
            String reason
    ) {
        ClientContextPayload ctx = clientContext != null ? clientContext : new ClientContextPayload();

        String studentName = firstNonBlank(ctx.getStudentName(), "Explorer");
        String gradeDisplay = normalizeGradeDisplay(ctx.getGradeLevel());
        String gradeEnum = gradeDisplay.toUpperCase(Locale.ROOT).replace(" ", "_");
        String learningStyle = firstNonBlank(ctx.getLearningStyle(), "INTERACTIVE").toUpperCase(Locale.ROOT);
        String difficultyPref = firstNonBlank(ctx.getDifficultyLevel(), "ADAPTIVE").toUpperCase(Locale.ROOT);

        double averageScore = resolveAverageScore(ctx);
        int starsEarned = ctx.getStarsEarned() != null ? ctx.getStarsEarned() : 0;
        int mapDone = ctx.getMapActivitiesDone() != null ? ctx.getMapActivitiesDone() : 0;
        int practiceDone = ctx.getPracticeActivitiesDone() != null ? ctx.getPracticeActivitiesDone() : 0;
        int streakDays = ctx.getCurrentStreakDays() != null ? ctx.getCurrentStreakDays() : 1;

        Map<String, SubjectLearningStatDto> subjectStats = new LinkedHashMap<>();
        List<String> weakSubjects = new ArrayList<>();
        List<String> strongSubjects = new ArrayList<>();

        if (ctx.getSubjectProgress() != null) {
            for (Map.Entry<String, Object> entry : ctx.getSubjectProgress().entrySet()) {
                double pct = extractPercentage(entry.getValue());
                String trend = pct > 0 && pct < 60.0 ? "NEEDS_ATTENTION"
                        : (pct == 0.0 ? "NOT_STARTED" : "STEADY");
                subjectStats.put(
                        entry.getKey(),
                        SubjectLearningStatDto.builder()
                                .subject(entry.getKey())
                                .masteryPercentage(pct)
                                .averageScore(pct)
                                .trend(trend)
                                .build()
                );
                if (pct > 0 && pct < 60.0) {
                    weakSubjects.add(entry.getKey());
                } else if (pct >= 75.0) {
                    strongSubjects.add(entry.getKey());
                }
            }
        }

        String recDifficulty = resolveRecommendedDifficulty(difficultyPref, averageScore);
        String performanceTier = resolvePerformanceTier(averageScore, mapDone + practiceDone);
        String focusSubject = weakSubjects.isEmpty() ? "Mathematics" : weakSubjects.get(0);

        StudentLearningProfileDto profile = StudentLearningProfileDto.builder()
                .userId(userId)
                .studentName(studentName)
                .gradeLevel(gradeDisplay)
                .gradeEnum(gradeEnum)
                .learningStyle(learningStyle)
                .difficultyPreference(difficultyPref)
                .starsEarned(starsEarned)
                .averageScore(averageScore)
                .mapActivitiesDone(mapDone)
                .practiceActivitiesDone(practiceDone)
                .currentStreakDays(streakDays)
                .subjectStats(subjectStats)
                .build();

        List<BadgeOpportunityDto> badgeOpportunities = mapDone == 0
                ? List.of(BadgeOpportunityDto.builder()
                        .badgeId("first_quest")
                        .badgeName("First Quest")
                        .icon("twemoji:star")
                        .requirement("Pass 1 Activity Map exercise (40%+)")
                        .progressText("0/1 map quests passed")
                        .urgency(0.98)
                        .build())
                : List.of();

        String mascotTip = averageScore >= 80.0
                ? String.format("Awesome %.0f%% score! Try %s %s quests to unlock your next batch!",
                        averageScore, recDifficulty.toLowerCase(Locale.ROOT), focusSubject)
                : String.format("Let's focus on %s at %s difficulty to build momentum!",
                        focusSubject, recDifficulty.toLowerCase(Locale.ROOT));

        LearningProfileAnalysisDto analysis = LearningProfileAnalysisDto.builder()
                .performanceTier(performanceTier)
                .recommendedDifficulty(recDifficulty)
                .strongSubjects(strongSubjects)
                .weakSubjects(weakSubjects)
                .preferredQuestionTypes(List.of("MCQ", "HOTSPOT", "MATCHING"))
                .badgeOpportunities(badgeOpportunities)
                .insightHeadline(mascotTip)
                .analysisNotes(List.of("Generated via AI Recommendation Service resilience fallback"))
                .build();

        List<RecommendationCandidateDto> courses = buildCourseFallbacks(ctx, gradeDisplay, recDifficulty, weakSubjects);
        List<RecommendationCandidateDto> activities = buildActivityFallbacks(focusSubject, gradeDisplay, recDifficulty);

        List<RecommendationCandidateDto> allRanked = new ArrayList<>();
        allRanked.addAll(activities);
        allRanked.addAll(courses);
        for (int i = 0; i < allRanked.size(); i++) {
            allRanked.get(i).setRank(i + 1);
        }

        Map<String, String> sourceHealth = new LinkedHashMap<>();
        sourceHealth.put("personalizedRecommendationTool", "fallback");
        sourceHealth.put("fallbackReason", firstNonBlank(reason, "Tool unavailable"));

        return RecommendationToolOutputDto.builder()
                .userId(userId)
                .generatedAt(Instant.now().toString())
                .mascotTip(mascotTip)
                .profile(profile)
                .analysis(analysis)
                .recommendations(allRanked)
                .recommendedCourses(courses)
                .recommendedActivities(activities)
                .studyTips(List.of())
                .sourceHealth(sourceHealth)
                .build();
    }

    private List<RecommendationCandidateDto> buildCourseFallbacks(
            ClientContextPayload ctx,
            String gradeDisplay,
            String recDifficulty,
            List<String> weakSubjects
    ) {
        List<RecommendationCandidateDto> result = new ArrayList<>();
        if (ctx.getCourses() != null && !ctx.getCourses().isEmpty()) {
            int limit = Math.min(4, ctx.getCourses().size());
            for (int i = 0; i < limit; i++) {
                Map<String, Object> c = ctx.getCourses().get(i);
                String subject = firstNonBlank(asString(c.get("subject")), "General");
                String title = firstNonBlank(asString(c.get("title")), subject + " Course");
                Long courseId = asLong(c.get("courseId") != null ? c.get("courseId") : c.get("id"));
                String idSuffix = courseId != null ? String.valueOf(courseId) : String.valueOf(i + 1);
                result.add(RecommendationCandidateDto.builder()
                        .recommendationId("fallback-course-" + idSuffix)
                        .itemType("COURSE")
                        .actionType("ENROLL")
                        .title(title)
                        .description(firstNonBlank(asString(c.get("description")), subject + " • " + gradeDisplay))
                        .subject(subject)
                        .gradeLevel(firstNonBlank(asString(c.get("gradeLevel")), gradeDisplay))
                        .difficulty(recDifficulty)
                        .courseId(courseId)
                        .courseTitle(title)
                        .icon(SUBJECT_ICONS.getOrDefault(subject, "twemoji:books"))
                        .targetPath("/courses")
                        .navigationState(Map.of("category", subject))
                        .reason(weakSubjects.contains(subject)
                                ? "Recommended to strengthen your " + subject + " skills."
                                : "Matched to your " + gradeDisplay + " curriculum.")
                        .tags(List.of(subject, gradeDisplay, "Fallback"))
                        .priorityScore(82.0 - (i * 4.0))
                        .rank(i + 1)
                        .build());
            }
            return result;
        }

        List<String[]> starters = List.of(
                new String[]{"Mathematics", gradeDisplay + " Numbers & Fractions Quest", "Build rock-solid arithmetic and fraction skills."},
                new String[]{"ICT", gradeDisplay + " Digital Explorer", "Learn computer fundamentals and safe digital tools."},
                new String[]{"Environmental Studies", gradeDisplay + " Ocean & Nature Lab", "Discover ecosystems, habitats, and conservation."}
        );
        for (int i = 0; i < starters.size(); i++) {
            String[] spec = starters.get(i);
            result.add(RecommendationCandidateDto.builder()
                    .recommendationId("starter-course-" + (i + 1))
                    .itemType("COURSE")
                    .actionType("ENROLL")
                    .title(spec[1])
                    .description(spec[2])
                    .subject(spec[0])
                    .gradeLevel(gradeDisplay)
                    .difficulty(recDifficulty)
                    .icon(SUBJECT_ICONS.getOrDefault(spec[0], "twemoji:books"))
                    .targetPath("/courses")
                    .navigationState(Map.of("category", spec[0]))
                    .reason("Starter " + gradeDisplay + " course while full analytics reconnect.")
                    .tags(List.of(spec[0], gradeDisplay, "Starter Track"))
                    .priorityScore(78.0 - (i * 4.0))
                    .rank(i + 1)
                    .build());
        }
        return result;
    }

    private List<RecommendationCandidateDto> buildActivityFallbacks(
            String focusSubject,
            String gradeDisplay,
            String recDifficulty
    ) {
        RecommendationCandidateDto mapQuest = RecommendationCandidateDto.builder()
                .recommendationId("fallback-act-map")
                .itemType("ACTIVITY")
                .actionType("PLAY_MAP")
                .title(focusSubject + " Activity Map Quest")
                .description(focusSubject + " • Earn Stars & Permanent Batches")
                .subject(focusSubject)
                .gradeLevel(gradeDisplay)
                .difficulty(recDifficulty)
                .icon(SUBJECT_ICONS.getOrDefault(focusSubject, "twemoji:world-map"))
                .targetPath("/courses")
                .navigationState(Map.of("category", focusSubject))
                .reason("Complete Content Creator quests on the Activity Map to earn stars and batches!")
                .tags(List.of(focusSubject, "Activity Map"))
                .priorityScore(90.0)
                .rank(1)
                .build();

        RecommendationCandidateDto practiceQuest = RecommendationCandidateDto.builder()
                .recommendationId("fallback-act-practice")
                .itemType("AI_PRACTICE")
                .actionType("GENERATE_PRACTICE")
                .title(focusSubject + " AI Practice Boost")
                .description("AI Practice • " + focusSubject + " • " + recDifficulty)
                .subject(focusSubject)
                .gradeLevel(gradeDisplay)
                .difficulty(recDifficulty)
                .activityType("MCQ")
                .icon("twemoji:sparkles")
                .targetPath("/generate-activity")
                .navigationState(Map.of("subject", focusSubject))
                .reason("Warm up with tailored AI practice questions before your next quest.")
                .tags(List.of(focusSubject, "AI Practice"))
                .priorityScore(84.0)
                .rank(2)
                .build();

        return List.of(mapQuest, practiceQuest);
    }

    private static double resolveAverageScore(ClientContextPayload ctx) {
        if (ctx.getAverageScore() != null) {
            return ctx.getAverageScore();
        }
        if (ctx.getLastScorePercentage() != null) {
            return ctx.getLastScorePercentage();
        }
        return 0.0;
    }

    private static String resolveRecommendedDifficulty(String difficultyPref, double averageScore) {
        if ("EASY".equals(difficultyPref) || "MEDIUM".equals(difficultyPref) || "HARD".equals(difficultyPref)) {
            if ("HARD".equals(difficultyPref) && averageScore > 0 && averageScore < 50.0) {
                return "MEDIUM";
            }
            return difficultyPref;
        }
        if (averageScore >= 80.0) {
            return "HARD";
        }
        if (averageScore >= 55.0) {
            return "MEDIUM";
        }
        return "EASY";
    }

    private static String resolvePerformanceTier(double averageScore, int totalActs) {
        if (totalActs == 0 && averageScore == 0.0) {
            return "STARTER";
        }
        if (averageScore >= 80.0) {
            return "PROFICIENT";
        }
        return "DEVELOPING";
    }

    private static String normalizeGradeDisplay(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Grade 4";
        }
        String digits = raw.replaceAll("\\D+", "");
        if ("3".equals(digits) || "4".equals(digits) || "5".equals(digits)) {
            return "Grade " + digits;
        }
        return "Grade 4";
    }

    private static double extractPercentage(Object value) {
        if (value instanceof Number num) {
            return num.doubleValue();
        }
        if (value instanceof Map<?, ?> map) {
            Object pct = map.get("percentage");
            if (pct instanceof Number num) {
                return num.doubleValue();
            }
        }
        return 0.0;
    }

    private static String firstNonBlank(String candidate, String fallback) {
        return candidate != null && !candidate.isBlank() ? candidate.trim() : fallback;
    }

    private static String asString(Object value) {
        return value != null ? String.valueOf(value) : null;
    }

    private static Long asLong(Object value) {
        if (value instanceof Number num) {
            return num.longValue();
        }
        if (value instanceof String str && !str.isBlank()) {
            try {
                return Long.parseLong(str.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
