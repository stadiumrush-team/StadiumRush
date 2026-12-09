# syntax=docker/dockerfile:1
# Builds any module of the Maven reactor. SERVICE is the module's artifactId, for example match-service.
FROM maven:3.9.16-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml ./
COPY infrastructure/ infrastructure/
COPY services/ services/
ARG SERVICE
# The Maven cache is shared between the image builds, so dependencies download once.
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -ntp -pl :${SERVICE} -am package -DskipTests && \
    cp "$(find . -path "*/target/${SERVICE}.jar" | head -n 1)" /app.jar

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app.jar app.jar
USER 10001
ENTRYPOINT ["java", "-jar", "app.jar"]
