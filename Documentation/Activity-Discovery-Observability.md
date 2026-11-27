# Activity Service — découverte et observabilité

Responsable : **Mohamed Aziz Sayhi**. Implémentation du chapitre 4 pour le microservice Activity, en conservant Spring Boot et Qdrant.

## Supports consultés

Les documents suivants ont été ouverts dans le cours Blackboard **Architecture web distribuée — 4DAS_I17**, le 27 novembre 2026 :

- [Introduction du chapitre 4](https://esprit.blackboard.com/ultra/courses/_31824_1/document/_3943589_1) : objectifs et parcours.
- [Le serveur de découverte](https://esprit.blackboard.com/ultra/courses/_31824_1/document/_3943596_1) : annuaire, cache, heartbeat, bail, éviction et auto-préservation.
- [Observabilité](https://esprit.blackboard.com/ultra/courses/_31824_1/document/_3943597_1) : health, info, metrics, loggers et propagation du statut.
- `Chapitre4_Service_Discovery_Eureka.pdf` : 35 pages.
- `Atelier_Eureka_server_Part1.pdf` : pages 2–5 pour serveur/client Spring Boot et instances multiples ; pages 6–7 pour l'exemple polyglotte.
- `Atelier_Observabilite_Actuator_Part2.pdf` : pages 2–4 pour Actuator, panne de dépendance et métriques ; page 5 pour les services Node.js/Python.

Les PDFs téléchargés restent locaux ; ils ne sont pas redistribués dans le dépôt.

## Adaptation au projet

L'exemple pédagogique utilise JobBoard, Candidat, Job, Meeting et Notification. Ici, la capacité métier reste **Activity** et la dépendance surveillée est **Qdrant**. Cette adaptation ne prétend pas réaliser les clients Node.js/Python du travail collectif JobBoard.

| Exigence du chapitre | Réalisation Activity |
|---|---|
| Serveur Eureka | Projet existant `Backend/eureka-server`, profil isolé `discovery-lab` sur 8761 |
| Enregistrement et découverte | Client Eureka explicite ; nom logique `activity-service` |
| Plusieurs instances | Deux JVM sur 8216 et 8218, identifiants différents |
| Liens du registre | `/actuator/health` et `/actuator/info` |
| Informations | Nom, version, description, équipe et responsable |
| Métriques | JVM et requêtes HTTP via Micrometer/Actuator |
| Santé métier | `QdrantHealthIndicator` : `/readyz` puis accès en lecture à `/collections` |
| Statut réel dans Eureka | `eureka.client.healthcheck.enabled=true` |
| Logs dynamiques | `/actuator/loggers` dans le profil local de laboratoire |
| Corrélation | `X-Correlation-Id` validé, renvoyé et ajouté au contexte des logs |
| Appels par nom | Client OpenFeign `activity-service`, sans URL d'instance codée en dur |
| Arrêt propre et crash | Vérifications distinctes du désenregistrement et de l'expiration du bail |

## Fichiers principaux

- `Backend/activity-service/src/main/resources/application.yml` : réglages communs.
- `application-discovery-lab.yml` : laboratoire local sans Config Server obligatoire.
- `observability/QdrantHealthIndicator.java` : vérification réseau avec timeouts bornés, sans écriture.
- `observability/RequestCorrelationFilter.java` : identifiant de corrélation et journal des requêtes, sans corps ni token.
- `discovery/ActivityHelloController.java` : réponse identifiant l'instance réellement appelée.
- `discovery/DiscoveryLabController.java` : inspection du cache de découverte et appel de démonstration.
- `scripts/activity-discovery-lab.py` : démarrage et contrôle des seuls processus du laboratoire.

## Lancement Windows

Prérequis : Java 17, Maven, Python 3.9+ et réseau pour le premier téléchargement. Le script récupère Qdrant **1.15.5** depuis sa release GitHub officielle et vérifie son SHA-256 avant extraction. Il ne requiert pas Docker et ne modifie pas les services Windows existants.

Depuis la racine du dépôt :

```powershell
mvn -B -ntp -pl Backend/activity-service,Backend/eureka-server -am verify
python scripts/activity-discovery-lab.py start
python scripts/activity-discovery-lab.py verify
```

| URL | Usage |
|---|---|
| http://127.0.0.1:8761 | Dashboard Eureka |
| http://127.0.0.1:8216/actuator/health | Santé détaillée de l'instance A |
| http://127.0.0.1:8218/actuator/health | Santé détaillée de l'instance B |
| http://127.0.0.1:8216/actuator/info | Informations du service |
| http://127.0.0.1:8216/actuator/metrics | Liste des métriques |
| http://127.0.0.1:8216/actuator/metrics/jvm.memory.used | Mémoire JVM |
| http://127.0.0.1:8216/actuator/metrics/http.server.requests | Compteurs et durées HTTP |
| http://127.0.0.1:8216/api/activities/hello | Identité de l'instance appelée |
| http://127.0.0.1:8216/api/activities/discovery/instances | Instances saines connues du consommateur |
| http://127.0.0.1:8216/api/activities/discovery/call | Appel OpenFeign réparti entre les instances |

Les ports doivent être libres. Le script refuse de remplacer un processus préexistant. Les deux JVM partagent le même Qdrant du laboratoire, comme des répliques d'un service accédant à la même dépendance logique.

Pour arrêter seulement ce laboratoire :

```powershell
python scripts/activity-discovery-lab.py stop
```

## Panne de Qdrant

```powershell
python scripts/activity-discovery-lab.py qdrant-stop
python scripts/activity-discovery-lab.py status
python scripts/activity-discovery-lab.py qdrant-start
```

Une dépendance Qdrant indisponible doit entraîner :

1. Le composant `qdrant` et le statut global deviennent `DOWN`, HTTP 503.
2. La readiness devient `DOWN` ; la liveness reste `UP`, puisque la JVM fonctionne encore.
3. Le client transmet `DOWN` à Eureka ; le registre peut garder la fiche de l'instance, mais les consommateurs ne doivent plus la choisir comme instance saine.
4. Après le retour de Qdrant, Activity repasse `UP` sans redémarrage de ses JVM.

Une simple requête `/readyz` ne prouve pas les droits de la base : le second contrôle `/collections` vérifie aussi l'accès en lecture. Aucune collection ni donnée métier n'est créée par cette sonde. Les erreurs exposées ne contiennent ni URL avec credentials, ni clé API.

## Cycle de vie et délais

| Réglage | Configuration commune | Processus du laboratoire |
|---|---:|---:|
| Heartbeat | 30 s | 2 s |
| Expiration du bail | 90 s | 6 s |
| Rafraîchissement du registre consommateur | 5 s | 2 s |
| Passage de la tâche d'éviction | Valeur serveur normale | 1 s |
| Auto-préservation | Activée sur le serveur normal | Désactivée uniquement par le profil de laboratoire |

Les délais du laboratoire sont accélérés pour observer les transitions. Ils ne sont pas une recommandation de production. Le retrait après crash dépend du bail, du passage de l'éviction et des caches ; il n'est pas instantané.

Le test distingue :

- **Heartbeat** : le timestamp de renouvellement dans le registre augmente.
- **Santé DOWN** : le processus reste vivant mais cesse d'être une cible saine.
- **Arrêt propre** : le contexte Spring se ferme et le client annule son enregistrement.
- **Crash** : le processus est interrompu sans désenregistrement ; Eureka le retire après expiration/éviction.

## Profils et protection

Le profil normal conserve le port Eureka 8762 utilisé par le projet et son Config Server. Le laboratoire utilise 8761, conformément à l'atelier, sans modifier les autres microservices.

Le laboratoire est lié à **127.0.0.1**. Il expose le changement de niveau des logs pour l'exercice. Le script de vérification active également `/actuator/shutdown` par arguments de lancement pour tester l'arrêt propre ; ce contrôle n'est pas exposé par la configuration normale.

Dans le profil `secure`, les métriques et les loggers nécessitent l'autorité `SCOPE_observability`. Les détails de santé sont limités aux appels autorisés dans la configuration commune. `/actuator/env` reste non exposé.

## Preuves et limites

Le résultat du test en conditions réelles est enregistré dans `.run/activity-discovery-lab/verification.json`. Il distingue la vérification avec Qdrant natif des doubles HTTP utilisés dans les tests JUnit. Les tests ne prétendent pas implémenter les recommandations métier : leurs routes restent à 501.

La corrélation des logs est réalisée. Un exporteur de traces distribuées (Zipkin/OpenTelemetry), Prometheus/Grafana et les fonctionnalités métier vectorielles ne sont pas ajoutés par ce chapitre.

Références techniques : [Spring Cloud Netflix](https://docs.spring.io/spring-cloud-netflix/docs/current/reference/html/index.html), [configuration Eureka](https://docs.spring.io/spring-cloud-netflix/reference/configprops.html), [sondes Qdrant](https://qdrant.tech/documentation/ops-monitoring/monitoring/).

## Résultat de la vérification du 27 novembre 2026

Le build Maven de l’ensemble des dix modules a réussi : **27 tests JUnit, zéro échec et zéro erreur**. Douze vérifications en conditions réelles ont également réussi avec Qdrant natif et Eureka : deux instances, renouvellement du bail, liens Actuator, métriques, niveau de logs, répartition OpenFeign, panne/reprise de Qdrant, arrêt propre, éviction après crash et maintien des routes métier non implémentées à 501.

[Rapport de vérification](Evidence/activity-discovery-verification.json). Les tests de portée d’accès utilisent un décodeur JWT simulé pour vérifier la politique 401/403/200 ; ils ne remplacent pas une recette Keycloak complète.
