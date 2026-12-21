# StadiumRush

Billetterie de matchs de football en microservices (Java 21, Spring Boot, Spring Cloud, Kafka, Keycloak, Angular).

## TP : Intégration Slack avec Jenkins

Le [Jenkinsfile](Jenkinsfile) compile le projet, lance les tests, crée les JAR et envoie une notification Slack au début et à la fin de chaque build.

- [Rapport du TP](docs/RAPPORT.md) ([version PDF](docs/RAPPORT.pdf))
- [Installer Jenkins et connecter Slack](jenkins/README.md)

| Étape | Action |
|---|---|
| Checkout | Récupère la branche et envoie « Build démarré » |
| Compilation | `mvn clean compile` |
| Tests | `mvn test` et publication des résultats JUnit |
| Échec simulé | Seulement si `SIMULER_ECHEC` est coché, pour tester la notification d'échec |
| Package | `mvn package` et archivage des JAR |
| Post Actions | Envoie le résultat : réussi, instable, en échec ou annulé |

## Captures d'exécution

### Build réussi

![Étapes du build réussi](docs/captures/pipeline-reussi.png)

![Résumé du build et JAR archivés](docs/captures/build-reussi.png)

### Tests

![16 tests réussis](docs/captures/tests.png)

### Build en échec (volontaire)

![Étapes du build en échec](docs/captures/pipeline-echec.png)

### Historique et console

![Historique des builds](docs/captures/historique.png)

![Début de la console Jenkins](docs/captures/console-build.png)

> Pour ces exécutions, Jenkins envoyait les messages à un récepteur HTTP local (`slack-test`) et non à un espace Slack réel. Voir le [rapport](docs/RAPPORT.md#notifications-slack).
