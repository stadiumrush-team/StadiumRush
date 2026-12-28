# StadiumRush

Billetterie de matchs de football en microservices (Java 21, Spring Boot, Spring Cloud, Kafka, Keycloak, Angular).

## TP : Images Docker, pipelines synchronisés et déploiement

Chaque composant a son pipeline Jenkins et publie ses images Docker dans un registry. Un troisième pipeline déploie l'ensemble avec Docker Compose.

- [Rapport du TP en PDF](docs/RAPPORT.pdf) ([version Markdown](docs/RAPPORT.md))
- [Installer Jenkins et lancer les pipelines](ci/README.md)

| Pipeline | Fichiers | Action |
|---|---|---|
| `stadiumrush-backend` | [Dockerfile](backend/Dockerfile), [Jenkinsfile](backend/Jenkinsfile) | JAR, tests, images, push |
| `stadiumrush-frontend` | [Dockerfile](frontend/Dockerfile), [Jenkinsfile](frontend/Jenkinsfile) | Image Angular et Nginx, push |
| `stadiumrush-deploy` | [docker-compose.yml](infra-deploy/docker-compose.yml), [Jenkinsfile](infra-deploy/Jenkinsfile) | Récupère les images, déploie et vérifie |

## Captures d'exécution

![Les trois pipelines dans Jenkins](docs/captures/jenkins-jobs.png)

![Pipeline backend](docs/captures/pipeline-backend.png)

![Pipeline frontend](docs/captures/pipeline-frontend.png)

![Conteneurs déployés et vérifiés](docs/captures/deploiement-verification.png)

![Application déployée](docs/captures/application.png)

> Ces exécutions ont utilisé un registry Docker local. Voir les [limites](docs/RAPPORT.md#9-limites).
