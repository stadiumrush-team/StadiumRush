# StadiumRush

Billetterie de matchs de football en microservices (Java 21, Spring Boot, Spring Cloud, Kafka, Keycloak, Angular).

## TP : Analyse SAST avec SonarQube

Le [Jenkinsfile](Jenkinsfile) compile le projet, lance les tests, puis envoie le code à SonarQube, qui tourne dans Docker. Le module [`security-lab`](security-lab) contient des failles volontaires pour tester l'analyse.

> `security-lab` est vulnérable exprès. Il ne doit jamais être déployé, ni fusionné dans `main`.

- [Rapport du TP](docs/RAPPORT.md) ([version PDF](docs/RAPPORT.pdf))
- [Installer SonarQube et Jenkins](ci/README.md)

| Étape | Action |
|---|---|
| Checkout | Récupère la branche |
| Compilation | `mvn clean test-compile` |
| Tests | `mvn test` et publication des résultats JUnit |
| Analyse SonarQube | Analyse le code et attend le résultat |
| Quality Gate | Marque le build « instable » s'il reste une vulnérabilité |
| Package | Crée et archive les JAR, sauf celui de `security-lab` |

**Résultat :** 9 vulnérabilités trouvées, note de sécurité D, Quality Gate refusé.

## Captures d'exécution

### Pipeline Jenkins

![Étapes du pipeline](docs/captures/jenkins-pipeline.png)

![Résumé du build et JAR archivés](docs/captures/jenkins-build.png)

![19 tests réussis](docs/captures/jenkins-tests.png)

### SonarQube

![Résumé SonarQube et Quality Gate refusé](docs/captures/sonar-resume.png)

![Liste des vulnérabilités](docs/captures/sonar-vulnerabilites.png)

![Détail de l'injection SQL](docs/captures/sonar-injection-sql.png)
