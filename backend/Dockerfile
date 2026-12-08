# Build stage: compile and package the Spring Boot jar. Tests run outside the image build
# (`mvn verify`), because the integration tests need Docker for Testcontainers.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q -DskipTests package && cp target/quizforge-backend-*.jar app.jar

# Runtime stage: JRE only, non-root user. Alpine's busybox provides wget for the health check.
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S quizforge && adduser -S quizforge -G quizforge
WORKDIR /app
COPY --from=build /workspace/app.jar app.jar
USER quizforge
EXPOSE 8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
