# Stage 1: Build the Spring Boot fat JAR with Maven Wrapper
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw

COPY src src
RUN ./mvnw -B -DskipTests package

# Stage 2: Minimal JRE runtime tuned for Render's 512 MB free container
FROM eclipse-temurin:21-jre
WORKDIR /app

RUN useradd --create-home --shell /bin/sh appuser
USER appuser

COPY --from=build /app/target/*.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=65.0", "-XX:+UseSerialGC", "-Xss512k", "-jar", "app.jar"]
