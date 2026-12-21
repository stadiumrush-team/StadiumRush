# Rapport : Analyse SAST avec SonarQube dans un pipeline Jenkins

**Projet :** StadiumRush
**Auteur :** Yassin Echouyakh
**Branche :** `SonarQubePipeLine-EchouyakhYassin`
**Date :** 21 décembre 2026

## Objectif

Analyser automatiquement la sécurité du code (SAST) à chaque build, avec SonarQube dans Docker et un pipeline Jenkins.

## Projet analysé

L'analyse porte sur les modules Java de StadiumRush et sur un module ajouté pour ce TP, `security-lab`. Ce module contient des failles volontaires : injections, XSS et mauvaises pratiques. Ses tests montrent que l'injection SQL et la faille XSS sont réellement exploitables.

## Environnement

SonarQube Community Build 26.12 et Jenkins tournent dans Docker. Le script `ci/setup.sh` les démarre, crée le projet, le Quality Gate et le jeton d'analyse. Les mots de passe et le jeton sont générés dans un fichier `.env` ignoré par Git.

## Pipeline

1. **Checkout** : récupère le code depuis GitHub.
2. **Compilation** : compile tous les modules Maven.
3. **Tests** : lance les tests et publie les résultats.
4. **Analyse SonarQube** : envoie le code à SonarQube et attend le résultat.
5. **Quality Gate** : refusé si la note de sécurité est inférieure à A.
6. **Package** : crée et archive les JAR, sauf celui du module vulnérable.

Un Quality Gate refusé rend le build « instable » sans l'arrêter, car les failles sont volontaires. Sur un vrai projet, il devrait bloquer le build.

## Résultats

| Mesure | Valeur (build #5) |
|---|---|
| Résultat du build | Instable, en 1 min 58 s |
| Tests | 19 réussis sur 19 |
| Vulnérabilités | 9 |
| Note de sécurité | D |
| Quality Gate | Refusé |

Les 9 vulnérabilités sont toutes dans `security-lab`. SonarQube n'en a signalé aucune dans les autres modules.

## Vulnérabilités détectées

| Règle | Problème | Sévérité | Correction |
|---|---|---|---|
| S2077 | Requête SQL construite par concaténation | Moyenne | Requête paramétrée avec `?` |
| S4790 | Hachage MD5 d'un mot de passe | Élevée | BCrypt ou Argon2 |
| S5542 | Chiffrement AES en mode ECB | Élevée | AES/GCM |
| S4830 (2 fois) | Certificats TLS non vérifiés | Élevée | Garder la vérification par défaut |
| S2245 | Jeton créé avec `Random` | Moyenne | `SecureRandom` |
| S3330 | Cookie sans `HttpOnly` | Faible | `setHttpOnly(true)` |
| S2092 | Cookie sans `Secure` | Faible | `setSecure(true)` |
| S4036 | Commande cherchée dans le `PATH` | Faible | Chemin absolu de la commande |

## Failles non détectées

Cinq failles présentes dans le code n'ont pas été signalées :

| Faille | Correction |
|---|---|
| XSS réfléchi (`/lab/hello`) | Échapper le texte avec `HtmlUtils.htmlEscape` |
| Injection de commande (`/lab/ping`) | Ne pas passer par le shell et valider l'adresse |
| Traversée de répertoires (`/lab/files`) | Vérifier que le chemin reste dans le dossier prévu |
| XXE (`/lab/xml`) | Interdire les DOCTYPE dans le parseur XML |
| Mot de passe écrit dans le code | Variable d'environnement ou coffre de secrets |

Pour les trois premières, il faut suivre une donnée depuis l'utilisateur jusqu'à son utilisation (analyse de flux, ou *taint analysis*). SonarQube réserve cette analyse à ses éditions payantes. Pour la XXE et le mot de passe, la cause n'a pas été recherchée.

Un résultat sans alerte ne prouve donc pas que le code est sûr. Il faut compléter SonarQube par une relecture du code et d'autres outils.

## Difficultés rencontrées

- **Mémoire :** Docker disposait de 2 Go seulement. SonarQube, Jenkins et l'analyse ensemble dépassaient cette limite. La mémoire de chaque programme a été réduite et chaque conteneur a une limite.
- **Webhook :** SonarQube refuse d'appeler une adresse de réseau privé. Au lieu de désactiver cette protection, le pipeline attend le résultat avec `sonar.qualitygate.wait`.

## Limites

- La couverture affichée est de 0 %, car aucun outil de couverture n'est configuré.
- Le frontend Angular n'est pas analysé.
- Le build est lancé à la main, car GitHub ne peut pas appeler un Jenkins local.
