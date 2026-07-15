############################################################
# Nexus backend — multi-stage build
############################################################
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
# Pre-fetch dependencies for better layer caching
RUN mvn -B dependency:go-offline || true
COPY src ./src
RUN mvn -B clean package -DskipTests

############################################################
FROM eclipse-temurin:21-jre
RUN useradd -r -u 1001 -g root nexus
WORKDIR /app
COPY --from=build /workspace/target/*.jar app.jar
RUN mkdir -p /var/lib/nexus/storage && chown -R nexus:root /var/lib/nexus /app
USER nexus
EXPOSE 8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
