# Build stage
FROM eclipse-temurin:25-jdk-alpine AS build
WORKDIR /app

# Cache Maven wrapper and dependencies
COPY pom.xml .
COPY .mvn .mvn
COPY mvnw .
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw dependency:go-offline -B

# Copy source and build
COPY src ./src
RUN ./mvnw clean package -DskipTests -B

# Runtime stage
FROM eclipse-temurin:25-jre-alpine
WORKDIR /app

# Run as non-root user
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
COPY --from=build /app/target/*.jar /app/app.jar

USER appuser

ENV PROFILE=local
EXPOSE 8080

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-Dspring.profiles.active=${PROFILE}", "-jar", "/app/app.jar"]
STOPSIGNAL SIGTERM
