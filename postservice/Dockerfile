# syntax=docker/dockerfile:1
# Build context is the repository root (multi-project Gradle build):
#   docker build -f postservice/Dockerfile .
FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /workspace
COPY . .
RUN --mount=type=cache,target=/root/.gradle chmod +x ./gradlew && ./gradlew :postservice:bootJar --no-daemon

FROM eclipse-temurin:17-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /workspace/postservice/build/libs/postservice-0.0.1-SNAPSHOT.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
