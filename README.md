# EDUGENAI SCRUM-235: AI Recommendation Service

Java Spring Boot microservice on port `8089` coordinating the downstream **Personalized Recommendation Tool**, **Recommendation DB (`recommendation_db`)**, **Redis Cache**, **Notification Service**, and **Student UI** REST APIs.

## Tech Stack
- Java 17 & Spring Boot `3.5.16`
- Spring Data JPA + MySQL (`recommendation_db`)
- Spring Data Redis (`redis://localhost:6379`)
- Spring `RestClient` HTTP integration with the Python Personalized Recommendation Tool
- Springdoc OpenAPI / Swagger UI (`/swagger-ui.html`)

## Run Locally

```powershell
.\mvnw.cmd spring-boot:run
```

## Run Tests

```powershell
.\mvnw.cmd test
```
