# Stage 1: Build Spring Boot fat JAR with Maven & JDK 17
FROM maven:3.9.9-eclipse-temurin-17 AS builder
WORKDIR /workspace

COPY pom.xml .
RUN mvn -B -q dependency:go-offline || true

COPY src ./src
RUN mvn -B -DskipTests clean package

# Stage 2: Minimal Eclipse Temurin 17 JRE runtime
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app

RUN groupadd --system appuser && useradd --system --gid appuser appuser
COPY --from=builder /workspace/target/*.jar /app/app.jar
RUN chown -R appuser:appuser /app

USER appuser
EXPOSE 8090

ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
