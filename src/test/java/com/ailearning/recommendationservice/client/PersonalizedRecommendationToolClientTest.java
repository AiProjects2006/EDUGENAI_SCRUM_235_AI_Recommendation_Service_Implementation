package com.ailearning.recommendationservice.client;

import com.ailearning.recommendationservice.config.RecommendationProperties;
import com.ailearning.recommendationservice.dto.request.ClientContextPayload;
import com.ailearning.recommendationservice.dto.response.RecommendationToolOutputDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class PersonalizedRecommendationToolClientTest {

    private MockRestServiceServer server;
    private PersonalizedRecommendationToolClient client;

    @BeforeEach
    void setUp() {
        RecommendationProperties properties = new RecommendationProperties();
        properties.getTool().setBaseUrl("http://localhost:8001");

        RestClient.Builder builder = RestClient.builder().baseUrl("http://localhost:8001");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new PersonalizedRecommendationToolClient(
                builder,
                properties,
                new RecommendationToolFallbackFactory()
        );
    }

    @Test
    void callsPythonToolGenerateEndpointAndForwardsAuthHeader() {
        String responseJson = """
                {
                  "userId": 42,
                  "generatedAt": "2026-11-29T12:00:00Z",
                  "mascotTip": "Retry Half & Quarter Quiz to boost your Mathematics score!",
                  "profile": {
                    "userId": 42,
                    "studentName": "Nethmi Perera",
                    "gradeLevel": "Grade 4",
                    "gradeEnum": "GRADE_4",
                    "learningStyle": "VISUAL",
                    "difficultyPreference": "ADAPTIVE",
                    "starsEarned": 25,
                    "averageScore": 45.0
                  },
                  "analysis": {
                    "performanceTier": "DEVELOPING",
                    "recommendedDifficulty": "MEDIUM",
                    "weakSubjects": ["Mathematics"],
                    "preferredQuestionTypes": ["HOTSPOT", "MCQ"]
                  },
                  "recommendations": [
                    {
                      "recommendationId": "map-activity-301",
                      "itemType": "ACTIVITY",
                      "actionType": "RETRY_MAP",
                      "title": "Half & Quarter Quiz",
                      "description": "Mathematics • MCQ",
                      "subject": "Mathematics",
                      "gradeLevel": "Grade 4",
                      "difficulty": "MEDIUM",
                      "priorityScore": 96.0,
                      "rank": 1
                    }
                  ],
                  "recommendedCourses": [],
                  "recommendedActivities": [],
                  "studyTips": [],
                  "sourceHealth": {
                    "userService": "ok",
                    "activityService": "ok"
                  }
                }
                """;

        server.expect(once(), requestTo("http://localhost:8001/api/v1/recommendations/user/42/generate"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer sample-jwt"))
                .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

        ClientContextPayload ctx = ClientContextPayload.builder()
                .studentName("Nethmi Perera")
                .gradeLevel("Grade 4")
                .learningStyle("VISUAL")
                .forceRefresh(true)
                .build();

        PersonalizedRecommendationToolClient.ToolCallOutcome outcome =
                client.generateWithOutcome(42L, ctx, "Bearer sample-jwt");

        server.verify();
        assertThat(outcome.fallbackUsed()).isFalse();
        RecommendationToolOutputDto output = outcome.output();
        assertThat(output.getUserId()).isEqualTo(42L);
        assertThat(output.getProfile().getStudentName()).isEqualTo("Nethmi Perera");
        assertThat(output.getAnalysis().getWeakSubjects()).containsExactly("Mathematics");
        assertThat(output.getRecommendations()).hasSize(1);
        assertThat(output.getRecommendations().get(0).getRank()).isEqualTo(1);
    }

    @Test
    void fallsBackGracefullyWhenToolReturnsServerError() {
        server.expect(once(), requestTo("http://localhost:8001/api/v1/recommendations/user/42/generate"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        ClientContextPayload ctx = ClientContextPayload.builder()
                .studentName("Nethmi Perera")
                .gradeLevel("Grade 4")
                .learningStyle("VISUAL")
                .averageScore(48.0)
                .subjectProgress(Map.of("Mathematics", Map.of("percentage", 38.0)))
                .build();

        PersonalizedRecommendationToolClient.ToolCallOutcome outcome =
                client.generateWithOutcome(42L, ctx, null);

        server.verify();
        assertThat(outcome.fallbackUsed()).isTrue();
        assertThat(outcome.fallbackReason()).contains("HTTP 503");

        RecommendationToolOutputDto output = outcome.output();
        assertThat(output.getUserId()).isEqualTo(42L);
        assertThat(output.getSourceHealth()).containsEntry("personalizedRecommendationTool", "fallback");
        assertThat(output.getAnalysis().getWeakSubjects()).containsExactly("Mathematics");
        assertThat(output.getRecommendations()).isNotEmpty();
        assertThat(output.getRecommendedCourses()).hasSize(3);
    }

    @Test
    void fallsBackToStarterTracksWhenToolUnreachableAndContextNull() {
        server.expect(once(), requestTo("http://localhost:8001/api/v1/recommendations/user/99/generate"))
                .andRespond(request -> {
                    throw new ResourceAccessException("Connection refused", new IOException("refused"));
                });

        PersonalizedRecommendationToolClient.ToolCallOutcome outcome =
                client.generateWithOutcome(99L, null, "");

        server.verify();
        assertThat(outcome.fallbackUsed()).isTrue();
        RecommendationToolOutputDto output = outcome.output();
        assertThat(output.getUserId()).isEqualTo(99L);
        assertThat(output.getProfile().getGradeLevel()).isEqualTo("Grade 4");
        assertThat(output.getAnalysis().getPerformanceTier()).isEqualTo("STARTER");
        assertThat(output.getRecommendations()).isNotEmpty();
        assertThat(output.getRecommendations().get(0).getRank()).isEqualTo(1);
    }

    @Test
    void reportsToolHealthAccurately() {
        server.expect(once(), requestTo("http://localhost:8001/health"))
                .andRespond(withSuccess("{\"status\":\"UP\"}", MediaType.APPLICATION_JSON));
        assertThat(client.isToolHealthy()).isTrue();

        server.reset();
        server.expect(once(), requestTo("http://localhost:8001/health"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        assertThat(client.isToolHealthy()).isFalse();
        server.verify();
    }
}
