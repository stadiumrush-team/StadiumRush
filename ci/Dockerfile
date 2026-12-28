FROM maven:3.9.16-eclipse-temurin-21 AS maven
FROM docker:29-cli AS docker

FROM jenkins/jenkins:lts-jdk21
COPY --from=maven /usr/share/maven /usr/share/maven
# Client Docker avec les plugins buildx et compose
COPY --from=docker /usr/local/bin/docker /usr/local/bin/docker
COPY --from=docker /usr/local/libexec/docker/cli-plugins /usr/local/libexec/docker/cli-plugins
USER root
RUN ln -s /usr/share/maven/bin/mvn /usr/local/bin/mvn
USER jenkins

COPY plugins.txt /usr/share/jenkins/ref/plugins.txt
RUN jenkins-plugin-cli --plugin-file /usr/share/jenkins/ref/plugins.txt

# Jenkins est configuré par fichier : pas d'assistant de démarrage
COPY casc.yaml /usr/share/jenkins/casc.yaml
ENV CASC_JENKINS_CONFIG=/usr/share/jenkins/casc.yaml
ENV JAVA_OPTS="-Djenkins.install.runSetupWizard=false -Xmx384m"
