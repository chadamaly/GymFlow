# =============================================================================
# Dockerfile template for a Spring Boot microservice (Java 21).
# Copy it as-is to the service folder (next to pom.xml).
# Multi-stage build: the final image contains only the JRE and the jar.
# =============================================================================

# --- Stage 1: build the jar with Maven ---
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
# Dependencies first: this layer is cached as long as pom.xml does not change
COPY pom.xml .
RUN mvn -B -q dependency:go-offline || true
COPY src ./src
RUN mvn -B -q package -DskipTests

# --- Stage 2: runtime image (no Maven, no source code) ---
FROM eclipse-temurin:21-jre
WORKDIR /app
# Run as a non-root user (security good practice)
RUN useradd --system --uid 1001 spring
COPY --from=build /app/target/*.jar /app/app.jar
USER spring
EXPOSE 8080
# The local docker-compose integration is not used in containers
ENV SPRING_DOCKER_COMPOSE_ENABLED=false
# MaxRAMPercentage: the JVM sizes its memory from the container limit
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
