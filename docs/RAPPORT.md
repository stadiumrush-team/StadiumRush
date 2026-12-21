# Rapport : Intégration Slack dans un pipeline Jenkins

**Projet :** StadiumRush
**Auteur :** Yassin Echouyakh
**Branche :** `SlackPipeLine-EchouyakhYassin`
**Date :** 21 décembre 2026

## Objectif

Automatiser la compilation et les tests de StadiumRush avec Jenkins, et prévenir l'équipe sur Slack du résultat de chaque build.

## Environnement

Jenkins tourne dans Docker (dossier [`jenkins/`](../jenkins)), avec Java 21 et Maven 3.9.16. Sa configuration est écrite dans `casc.yaml` : le job, le compte administrateur et le plugin Slack sont créés au démarrage. Il utilise le port 8090, car le port 8080 est celui de l'API Gateway.

## Pipeline

1. **Checkout** : récupère le code depuis GitHub.
2. **Compilation** : compile les cinq modules Maven.
3. **Tests** : lance les tests et publie les résultats.
4. **Échec simulé** : étape facultative pour tester la notification d'échec.
5. **Package** : crée et archive les JAR.

Les modules Maven sont construits en parallèle (`-T 1C`) pour réduire la durée du build.

## Notifications Slack

La fonction `notifierSlack` du Jenkinsfile utilise l'étape `slackSend` du plugin Slack Notification. Chaque message contient le job, le numéro du build, la branche, la durée et un lien vers le build.

| Événement | Couleur |
|---|---|
| Build démarré | Bleu |
| Build réussi | Vert |
| Build instable | Orange |
| Build en échec | Rouge |
| Build annulé | Gris |

Le secret du webhook est un credential Jenkins (`slack-token`) lu depuis un fichier `.env` ignoré par Git. Il n'apparaît pas dans le dépôt.

## Résultats

| Build | Résultat | Durée | Tests | Messages envoyés |
|---|---|---|---|---|
| #1 | Réussi | 1 min 10 s | 16 réussis sur 16 | Démarré, réussi |
| #2 (`SIMULER_ECHEC`) | Échec volontaire | 32 s | 16 réussis sur 16 | Démarré, en échec |

Les captures sont dans le [README](../README.md#captures-dexécution).

## Limites

- **Slack :** ces deux builds ont été testés avec un récepteur HTTP local à la place de Slack. Il a bien reçu les quatre messages. L'affichage dans un vrai canal Slack n'a pas été testé.
- **Messages « instable » et « annulé » :** ils sont écrits dans le Jenkinsfile, mais ces deux cas n'ont pas été exécutés.
- **Tests :** les 16 tests concernent le Seat Service. Les autres modules sont compilés, mais n'ont pas de tests.
- **Frontend :** le pipeline ne construit pas l'application Angular. Sa compilation a été vérifiée séparément, sans erreur.
- **Déclenchement :** le build est lancé à la main, car GitHub ne peut pas appeler un Jenkins local.
