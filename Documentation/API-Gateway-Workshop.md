# API Gateway — mise en œuvre de l'atelier

Extension de la version partagée, intégrée à `main` après validation de publication.

## Fonctionnalités

| Élément du TP | Mise en œuvre |
|---|---|
| Entrée unique et découverte | Gateway `8180`, registre Eureka `8762`, destinations `lb://...` |
| Algorithme par défaut | Round Robin ; journalisation de la classe utilisée et des destinations réellement choisies |
| Stratégie spécifique | Profil `random` : Random pour Forecast uniquement ; autres services en Round Robin |
| OpenAPI par microservice | `/v3/api-docs` et `/swagger-ui/index.html` sur chacun des sept services |
| Portail unifié | `http://127.0.0.1:8180/swagger-ui/index.html`, sélecteur des sept services |
| Tests Postman | Collection exportée, exécutée réellement avec Newman sur la pile locale |
| Bonus Circuit Breaker | Resilience4j sur les lectures Forecast, fallback HTTP 503, ouverture et récupération testées |

## Documentation exposée par le Gateway

| Service | Documentation OpenAPI | Exemple de requête via Gateway |
|---|---|---|
| Weather | `/openapi/weather` | `/api/weather/design` |
| Forecast | `/openapi/forecast` | `/api/forecasts/TUNIS/runs` |
| Alert | `/openapi/alert` | `/api/alerts/design` |
| Air Quality | `/openapi/air-quality` | `/api/air-quality/design` |
| User | `/openapi/user` | `/api/users/design` |
| Activity | `/openapi/activity` | `/api/activities` |
| DataHub | `/openapi/datahub` | `/api/datahub/design` |

Les cinq services encore au stade de conception documentent leurs points d'accès réels et leurs réponses 501. Ajouter Swagger ne crée pas leur CRUD. Les serveurs OpenAPI relatifs permettent à « Try it out » de conserver l'origine du portail Gateway. Le profil `secure` conserve les règles JWT existantes ; ce protocole de test local ne constitue pas une validation Keycloak.

## Circuit Breaker Forecast

La preuve de répartition conserve la classe d'algorithme et les ports effectivement choisis. Une actualisation Eureka peut modifier l'ordre de la liste d'instances ; une alternance parfaite des ports n'est donc pas une garantie en présence de rafraîchissements. Le test vérifie la stratégie active et la desserte des deux instances, sans déduire un algorithme d'une courte série aléatoire.

La route `forecast-read-resilient` applique le filtre uniquement à `GET /api/forecasts/**`. Les écritures passent par la route Forecast normale, sans reprise automatique ni exécution cachée.

- Fenêtre : quatre appels, minimum quatre observations, seuil d'échec 50 %.
- Erreurs comptées : exceptions de transport, délais dépassés, HTTP 500/502/503/504.
- Un résultat 404 reste une absence de ressource, sans ouvrir le circuit.
- Délai maximal d'une lecture : quatre secondes.
- État OPEN : attente de cinq secondes avant les sondes HALF_OPEN.
- Deux sondes autorisées ; la réussite permet le retour à CLOSED.
- Fallback : HTTP 503, `degraded: true`, aucun résultat météo inventé.

En profil local `integration` sans `secure`, `GET /api/gateway/resilience/forecast` expose l'état et les compteurs du circuit en lecture seule. Ce diagnostic est absent hors de ce profil.

## Vérifier et reproduire

Prérequis Windows : Java 17, Maven, Python 3, Node/npm et Google Chrome installé dans son répertoire standard. La première installation télécharge les binaires officiels de MongoDB/Qdrant dans `.tools` avec vérification SHA256, ainsi que Newman et le pilote de capture navigateur.

```powershell
cd D:\MeteoSentinel-Integration
mvn -B -ntp verify
python scripts/setup-integration-databases.py
python scripts/verify-team-integration.py
```

Le script démarre les sept services et deux instances Forecast, de vraies bases MongoDB/Qdrant, Eureka et Gateway. Il vérifie les CRUD, les sept contrats OpenAPI, le portail, les sélections Round Robin/Random, les redémarrages et les suppressions. Il exécute ensuite la collection Postman, capture le portail dans Chrome et arrête réellement les deux JVM Forecast pour observer le fallback, OPEN puis la récupération après redémarrage. Les données et processus du test sont isolés ; les applications déjà présentes sur les ports requis ne sont pas arrêtées.

La collection `Documentation/Integration/Team-Integration.postman_collection.json` contient des requêtes exécutables par Postman ou Newman. Les opérations sont ordonnées et suppriment leurs propres enregistrements de test. Pour une exécution indépendante, maintenir la pile locale en fonctionnement, puis lancer :

```powershell
node .tools/postman/node_modules/newman/bin/newman.js run Documentation/Integration/Team-Integration.postman_collection.json
```

Les rapports détaillés, les journaux de répartition, la capture réelle du portail et le résultat Newman sont enregistrés sous `.run/team-integration-<date>`, puis les preuves retenues sont regroupées dans `Documentation/Integration/Workshop`.

## Résultats vérifiés le 2 décembre 2026

- 33 tests automatisés : aucun échec.
- 41 contrôles d'intégration réels : tous réussis.
- Collection Postman : 24 requêtes et 48 assertions, aucun échec avec Newman.
- Sept choix vérifiés dans le navigateur ; « Try it out » a exécuté `GET http://127.0.0.1:8180/api/activities?limit=20` avec une réponse 200.
- Arrêt réel des deux instances Forecast : fallback 503 et état OPEN, puis retour CLOSED après redémarrage.

[Rapport d'intégration](Integration/Workshop/report.json), [résultat Newman](Integration/Workshop/newman-report.json), [capture du portail](Integration/Workshop/swagger-portal.png), [exécution Swagger](Integration/Workshop/swagger-try-it-out.png), [capture Forecast](Integration/Workshop/swagger-forecast.png).

Les rapports ont été collectés avant le commit de publication : leurs métadonnées « localUncommittedChanges » et « pushed » décrivent l'état au moment du test. La version commune est publiée dans `main`.

Implémentation du filtre selon la [documentation officielle Spring Cloud Gateway](https://docs.spring.io/spring-cloud-gateway/reference/spring-cloud-gateway-server-webflux/gatewayfilter-factories/circuitbreaker-filter-factory.html).
