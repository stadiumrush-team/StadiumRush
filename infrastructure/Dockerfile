
FROM maven:3.9.16-eclipse-temurin-21 AS build
WORKDIR /workspace

COPY pom.xml ./
COPY infrastructure/ infrastructure/
COPY services/ services/

ARG SERVICE
RUN mvn -B -ntp -pl infrastructure/${SERVICE} -am package && \
    cp infrastructure/${SERVICE}/target/${SERVICE}.jar /app.jar

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app.jar app.jar
USER 10001
ENTRYPOINT ["java", "-jar", "app.jar"]
