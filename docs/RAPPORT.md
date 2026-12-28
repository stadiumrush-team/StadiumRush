# Rapport : Images Docker, pipelines synchronisés et déploiement

**Projet :** StadiumRush
**Auteur :** Yassin Echouyakh
**Branche :** `DockerPipeLine-EchouyakhYassin`
**Date :** 28 décembre 2026

## 1. Objectifs

- Construire les artifacts (fichiers JAR).
- Créer les images Docker et les publier dans un registry.
- Synchroniser les pipelines.
- Déployer l'ensemble de manière cohérente.

## 2. Organisation

L'énoncé propose un dépôt par composant. StadiumRush est un dépôt unique partagé par l'équipe : chaque dépôt de l'énoncé devient donc un dossier, avec son propre pipeline.

| Énoncé | Dossier | Contenu |
|---|---|---|
| `frontend-repo` | `frontend/` | `Dockerfile`, `nginx.conf`, `Jenkinsfile` |
| `backend-repo` | `backend/` | `Dockerfile`, `Jenkinsfile` |
| `infra-deploy-repo` | `infra-deploy/` | `docker-compose.yml`, `Jenkinsfile` |

Le dossier `ci/` contient la configuration de Jenkins, qui tourne lui-même dans Docker.

```
stadiumrush-backend  : JAR + tests -> images -> push --+
                                                       +--> stadiumrush-deploy : pull -> up -d
stadiumrush-frontend : image Angular -------> push ----+
```

![Les trois pipelines dans Jenkins](captures/jenkins-jobs.png)

## 3. Artifacts et tests

Le pipeline backend lance `mvn clean package`. Il produit les huit JAR du projet, exécute les tests, puis archive les fichiers dans Jenkins.

![JAR archivés par le pipeline backend](captures/artifacts.png)

![65 tests réussis](captures/tests.png)

## 4. Images Docker

**Backend.** L'image contient le JAR déjà construit et testé par le pipeline. C'est donc le même fichier qui est testé, archivé et déployé.

```dockerfile
FROM eclipse-temurin:21-jre
WORKDIR /app
ARG JAR
COPY ${JAR} app.jar
USER 10001
ENTRYPOINT ["java", "-jar", "app.jar"]
```

**Frontend.** La première étape compile Angular. La seconde ne garde que les fichiers produits, servis par Nginx.

```dockerfile
FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build

FROM nginx:1.29-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/stadiumrush/browser /usr/share/nginx/html
```

Chaque image reçoit deux tags : une version unique (numéro du build et commit, par exemple `1-c741530`) et `latest`.

| Image | Rôle | Taille |
|---|---|---|
| `stadiumrush-backend` | Match Service | 661 Mo |
| `stadiumrush-config` | Config Server, nécessaire au démarrage du backend | 562 Mo |
| `stadiumrush-frontend` | Angular et Nginx | 93 Mo |

## 5. Pipelines Build et Push

![Pipeline backend](captures/pipeline-backend.png)

![Pipeline frontend](captures/pipeline-frontend.png)

Le nom d'utilisateur et le token du registry sont un credential Jenkins (`dockerhub`), lu depuis un fichier `.env` ignoré par Git. Le token est transmis par l'entrée standard, il n'apparaît donc pas dans la console.

![Publication des images dans le registry](captures/push-registry.png)

## 6. Synchronisation

Après un push réussi, chaque pipeline lance `stadiumrush-deploy` en lui donnant la version de son image. L'autre composant utilise `latest`.

```groovy
build job: 'stadiumrush-deploy', wait: false,
      parameters: [string(name: 'BACKEND_TAG', value: env.VERSION)]
```

- Un seul déploiement s'exécute à la fois (`disableConcurrentBuilds`).
- Si une image n'est pas encore dans le registry, le déploiement est reporté au prochain push.
- Pour revenir en arrière, il suffit de relancer `stadiumrush-deploy` avec une ancienne version.

![Déploiement lancé par le pipeline frontend](captures/deploiement-declenchement.png)

## 7. Déploiement

Le fichier `docker-compose.yml` utilise seulement des images du registry. Il démarre quatre conteneurs dans l'ordre : `db` (PostgreSQL 15) et `config`, puis `backend`, puis `frontend`. Chacun attend que le précédent soit en bonne santé.

La dernière étape appelle `/matches` à travers le frontend. La réponse passe par Nginx, le backend et la base de données.

![Conteneurs en bonne santé et réponse de l'API](captures/deploiement-verification.png)

![Application déployée sur http://localhost:4200](captures/application.png)

Les deux matchs affichés sont des données de démonstration ajoutées par le pipeline (`infra-deploy/demo.sql`).

## 8. Résultats

| Pipeline | Build | Résultat | Durée |
|---|---|---|---|
| `stadiumrush-backend` | #1 | Réussi, 65 tests sur 65 | 3 min 6 s |
| `stadiumrush-frontend` | #1 | Réussi | 3 min 55 s, attente comprise |
| `stadiumrush-deploy` | #1, lancé par le backend | Réussi | 1 min 44 s |
| `stadiumrush-deploy` | #2, lancé par le frontend | Réussi | 43 s |
| `stadiumrush-deploy` | #3, version inexistante demandée exprès | Reporté (« Not built »), l'application reste en ligne | 4 s |

## 9. Limites

- **Docker Hub :** ces exécutions ont utilisé un registry Docker local (`localhost:5000`). Pour publier sur Docker Hub, il faut renseigner le compte et le token dans `ci/.env`. Les Jenkinsfiles ne changent pas, mais cette publication n'a pas encore été testée.
- **Services déployés :** seul le Match Service est déployé côté backend. Les autres services sont compilés et testés, mais les pages de réservation et de billets ne fonctionnent pas dans ce déploiement.
- **Retour en arrière :** redéployer une ancienne version est prévu, mais n'a pas été essayé, car une seule version existe pour le moment.
- **Déclenchement :** les pipelines backend et frontend sont lancés à la main, car GitHub ne peut pas appeler un Jenkins local.
- **Sécurité :** Jenkins a accès au Docker de la machine. C'est acceptable sur un poste local, pas sur un serveur partagé.
