# Multi-stage Docker build for Bingo Ktor Backend
FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /app
COPY . .
RUN BUILD_BACKEND_ONLY=true ./gradlew :backend:shadowJar --no-daemon -Porg.gradle.java.installations.auto-download=false

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/backend/build/libs/*-all.jar /app/app.jar
EXPOSE 8080
ENV PORT=8080
CMD ["java", "-jar", "/app/app.jar"]
