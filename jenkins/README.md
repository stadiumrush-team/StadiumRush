# Jenkins et Slack

## 1. Créer le webhook Slack

1. Sur https://api.slack.com/apps, choisir **Create New App**, puis **From scratch**.
2. Dans **Incoming Webhooks**, activer l'option et cliquer sur **Add New Webhook**.
3. Choisir le canal, puis copier l'URL `https://hooks.slack.com/services/Txxx/Bxxx/xxx`.

## 2. Configurer

Copier `.env.example` vers `.env` dans ce dossier, puis remplir :

- `JENKINS_ADMIN_PASSWORD` : le mot de passe du compte `admin`
- `SLACK_TOKEN` : seulement la fin de l'URL, `Txxx/Bxxx/xxx`
- `SLACK_CHANNEL` : le canal choisi

Le fichier `.env` est ignoré par Git.

## 3. Lancer

Depuis ce dossier :

```
docker compose up -d --build
```

Ouvrir http://localhost:8090, se connecter avec `admin`, puis lancer le job `stadiumrush-slack`. Le premier build ne propose pas encore le paramètre `SIMULER_ECHEC` : il apparaît à partir du deuxième.
