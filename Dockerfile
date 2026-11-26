# Multi-stage Docker build for Bingo Ktor Backend
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app
COPY . .
# --console=plain and --stacktrace make the real Gradle error visible in Render's build log.
# --no-configuration-cache: a one-shot container build gains nothing from the cache.
RUN BUILD_BACKEND_ONLY=true ./gradlew :backend:shadowJar --no-daemon --console=plain --stacktrace --no-configuration-cache -Porg.gradle.java.installations.auto-download=false

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /app/backend/build/libs/*-all.jar /app/app.jar
EXPOSE 8080
ENV PORT=8080
CMD ["java", "-jar", "/app/app.jar"]
