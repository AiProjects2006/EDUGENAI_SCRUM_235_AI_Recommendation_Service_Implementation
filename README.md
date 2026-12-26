# EDUGENAI SCRUM-235: AI Recommendation Service

Java Spring Boot microservice on port `8089` coordinating the downstream **Personalized Recommendation Tool**, **Recommendation DB (`recommendation_db`)**, **Redis Cache**, **Notification Service**, and **Student UI** REST APIs.

## Tech Stack
- Java 17 & Spring Boot `3.5.16`
- Spring Data JPA + MySQL (`recommendation_db`)
- Spring Boot Web, Spring Data JPA + MySQL (`recommendation_db`), Spring Data Redis, and `RestClient` Python tool integration (`/api/v1/recommendations/...`)

## Implemented Feature Branches

1. `feature/setup-and-entities`: `pom.xml`, `application.yml` (`8089`, MySQL, Redis), `Dockerfile`, JPA entities (`StudentLearningProfileEntity`, `RecommendationEntity`, `RecommendationFeedbackEntity`), repositories, and DTOs
2. `feature/recommendation-tool-client`: `PersonalizedRecommendationToolClient` (`RestClient` HTTP client + `RecommendationToolFallbackFactory` resilience fallback + `MockRestServiceServer` tests)
3. `feature/recommendation-db-and-redis-cache`: `RecommendationPersistenceService` (MySQL/JPA persistence + sticky `DISMISSED` status + feedback) and `RecommendationCacheService` (`rec:user:{userId}:v1`, TTL, and invalidation)
4. `feature/recommendation-processing`: `RecommendationProcessingService` (cache-first lookup, sticky dismissed-ID filtering & rank re-indexing, Python tool invocation, DB persistence, Redis cache warm-up, feedback handling, and activity-completed cache invalidation)
5. `feature/recommendation-rest-api`: `RecommendationController`, `HealthController`, `CorsConfig`, and `GlobalExceptionHandler` exposing `/health`, `/api/v1/recommendations/user/{userId}`, `/generate`, `/profile`, `/{recommendationId}/feedback`, and `/events/activity-completed` on port `8089`

## Run Locally

```powershell
.\mvnw.cmd spring-boot:run
```

## Run Tests

```powershell
.\mvnw.cmd test
```
