# Build stage
FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -B -ntp -Dmaven.wagon.http.retryHandler.count=5 -Dmaven.wagon.http.retryHandler.requestSentEnabled=true clean package -DskipTests

# Run stage
FROM eclipse-temurin:21-jre-alpine
RUN apk upgrade --no-cache
WORKDIR /app

# Add security: run as non-root user
RUN addgroup -S -g 10001 appgroup && adduser -S -u 10001 -G appgroup appuser

# Copy the jar from build stage
COPY --chown=10001:10001 --from=build /app/target/*.jar app.jar
USER 10001:10001

# Expose the default Spring Boot port
EXPOSE 8083

# Health check
HEALTHCHECK --interval=30s --timeout=3s --start-period=60s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider http://localhost:8083/actuator/health || exit 1

# Run the application
ENTRYPOINT ["java", "-jar", "app.jar"]
