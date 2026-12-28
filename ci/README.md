# Jenkins, Docker Hub et déploiement

Prérequis : Docker démarré.

## 1. Configurer

Copier `.env.example` vers `.env` dans ce dossier, puis remplir :

- `JENKINS_ADMIN_PASSWORD` : mot de passe du compte `admin` de Jenkins
- `POSTGRES_PASSWORD` : mot de passe de la base déployée
- `DOCKERHUB_USER` et `DOCKERHUB_TOKEN` : compte Docker Hub et token avec les droits **Read & Write**

Le fichier `.env` est ignoré par Git.

Pour tester sans Docker Hub, utiliser le registry local : `REGISTRY=localhost:5000`, `DOCKERHUB_USER=stadiumrush`, `DOCKERHUB_TOKEN=local`.

## 2. Lancer

Depuis ce dossier :

```
docker compose up -d --build
```

Avec le registry local, ajouter le profil `local` :

```
docker compose --profile local up -d --build
```

## 3. Exécuter les pipelines

Ouvrir http://localhost:8092, se connecter avec `admin`, puis lancer `stadiumrush-frontend` et `stadiumrush-backend`. Chacun publie ses images, puis lance `stadiumrush-deploy`.

Tant qu'une des images manque dans le registry, le déploiement est reporté (build « Not built »).

| Service déployé | Adresse |
|---|---|
| Application | http://localhost:4200 |
| API des matchs | http://localhost:8081/matches |

## Arrêter

```
docker compose -p stadiumrush-prod stop
docker compose --profile local stop
```
