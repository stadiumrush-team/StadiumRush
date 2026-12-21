# SonarQube et Jenkins

Prérequis : Docker démarré et Git Bash. Docker doit avoir au moins 2 Go de mémoire.

Depuis la racine du projet :

```
bash ci/setup.sh
```

Le script démarre SonarQube et Jenkins, puis les relie. Les mots de passe du compte `admin` sont générés dans `ci/.env`, ignoré par Git.

| Service | Adresse |
|---|---|
| SonarQube | http://localhost:9000 |
| Jenkins | http://localhost:8091 |

Dans Jenkins, se connecter avec `admin` et lancer le job `stadiumrush-sonarqube`.

Pour tout arrêter, depuis le dossier `ci` : `docker compose stop`.
