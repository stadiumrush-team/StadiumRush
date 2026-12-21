#!/usr/bin/env bash
# Démarre SonarQube et Jenkins, puis les relie. À lancer depuis Git Bash : bash ci/setup.sh
# Les mots de passe et le jeton sont générés dans ci/.env, ignoré par Git.
set -euo pipefail
cd "$(dirname "$0")"

SONAR=http://localhost:9000
nouveau_mdp() { echo "Aa1!$(head -c 18 /dev/urandom | base64 | tr -d '/+=')"; }

if [ ! -f .env ]; then
    printf 'SONAR_ADMIN_PASSWORD=%s\nJENKINS_ADMIN_PASSWORD=%s\n' "$(nouveau_mdp)" "$(nouveau_mdp)" > .env
fi
SONAR_ADMIN_PASSWORD=$(grep '^SONAR_ADMIN_PASSWORD=' .env | cut -d= -f2-)

api() { curl -fsS -u "admin:$SONAR_ADMIN_PASSWORD" "$@"; }

docker compose up -d sonarqube
echo "Attente de SonarQube..."
for _ in $(seq 90); do
    curl -s "$SONAR/api/system/status" | grep -q '"status":"UP"' && break
    sleep 2
done
curl -s "$SONAR/api/system/status" | grep -q '"status":"UP"' || { echo "SonarQube ne répond pas"; exit 1; }

if ! grep -q '^SONAR_TOKEN=' .env; then
    # Premier lancement : remplacer le mot de passe admin par défaut
    curl -fsS -u admin:admin -X POST "$SONAR/api/users/change_password" \
        --data-urlencode login=admin --data-urlencode previousPassword=admin \
        --data-urlencode "password=$SONAR_ADMIN_PASSWORD"

    api -X POST "$SONAR/api/projects/create" -d project=stadiumrush -d name=StadiumRush -d mainBranch=main > /dev/null

    # Quality Gate : aucune faille et tous les points sensibles relus, sur tout le code
    api -X POST "$SONAR/api/qualitygates/create" -d name=StadiumRush-SAST > /dev/null
    api "$SONAR/api/qualitygates/show?name=StadiumRush-SAST" | grep -oE '"id":"[^"]+","metric"' | cut -d'"' -f4 |
        while read -r id; do api -X POST "$SONAR/api/qualitygates/delete_condition" -d "id=$id"; done
    api -X POST "$SONAR/api/qualitygates/create_condition" -d gateName=StadiumRush-SAST \
        -d metric=security_rating -d op=GT -d error=1 > /dev/null
    api -X POST "$SONAR/api/qualitygates/create_condition" -d gateName=StadiumRush-SAST \
        -d metric=security_hotspots_reviewed -d op=LT -d error=100 > /dev/null
    api -X POST "$SONAR/api/qualitygates/select" -d gateName=StadiumRush-SAST -d projectKey=stadiumrush

    api -X POST "$SONAR/api/webhooks/create" -d name=Jenkins -d project=stadiumrush \
        -d url=http://jenkins:8080/sonarqube-webhook/ > /dev/null

    # Jeton limité à l'analyse de ce projet
    TOKEN=$(api -X POST "$SONAR/api/user_tokens/generate" -d name=jenkins \
        -d type=PROJECT_ANALYSIS_TOKEN -d projectKey=stadiumrush | sed 's/.*"token":"\([^"]*\)".*/\1/')
    echo "SONAR_TOKEN=$TOKEN" >> .env
fi

docker compose up -d --build jenkins
echo "Attente de Jenkins..."
jenkins_pret() { [ "$(curl -s -o /dev/null -w "%{http_code}" http://localhost:8091/job/stadiumrush-sonarqube/)" = 200 ]; }
for _ in $(seq 60); do
    jenkins_pret && break
    sleep 2
done
jenkins_pret || { echo "Jenkins n'a pas démarré : voir docker compose logs jenkins"; exit 1; }

echo "SonarQube : $SONAR"
echo "Jenkins   : http://localhost:8091 (job stadiumrush-sonarqube)"
echo "Compte admin : mots de passe dans ci/.env"
