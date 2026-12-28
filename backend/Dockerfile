# Image d'un service Spring Boot, à partir du JAR construit et testé par le pipeline.
# Contexte : le dossier target du service. Exemple depuis la racine :
#   docker build -f backend/Dockerfile --build-arg JAR=config-service.jar infrastructure/config-service/target
FROM eclipse-temurin:21-jre
WORKDIR /app
ARG JAR
COPY ${JAR} app.jar
USER 10001
ENTRYPOINT ["java", "-jar", "app.jar"]
