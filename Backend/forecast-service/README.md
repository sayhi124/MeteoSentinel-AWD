# Atelier d’observabilité avec Spring Boot Actuator

> **Version intégrée de l'équipe :** nom Eureka `forecast-service`, port `8212`, Eureka `8762`, Gateway partagé `8180`. Le module utilise le parent Maven commun. Les ports `8086/8085/8761` ci-dessous correspondent à l'atelier autonome historique. Voir [le guide d'intégration](../../Documentation/Team-Integration.md). Le dossier `api-gateway` conserve l'atelier original ; ne pas le démarrer en parallèle du Gateway partagé.

**Partie individuelle · Forecast Service · Dhia Borzli**

## Mise en situation

Forecast Service fournit les prévisions horaires d’une ville et conserve leurs versions dans MongoDB. Si MongoDB tombe, le processus Spring Boot peut continuer à envoyer des heartbeats. Actuator vérifie la disponibilité de la base et transmet l’état du service à Eureka.

## Objectifs

- Lire la santé, les informations et les métriques de Forecast Service.
- Vérifier que l’arrêt et le redémarrage de MongoDB se reflètent dans Actuator et Eureka.
- Modifier le niveau de logs à chaud.

## Point de départ

| Composant | Port | Rôle |
|---|---:|---|
| MongoDB | 27017 | Stocke les versions de prévisions dans la base `forecast`. |
| Eureka Server | 8761 | Affiche l’état des instances enregistrées. |
| Forecast Service | 8086 | Sert la prévision courante et l’historique par ville. |

Démarrer MongoDB et le serveur Eureka de l’atelier précédent, puis lancer Forecast Service à la racine du projet.

```powershell
.\mvnw.cmd spring-boot:run
```

## Partie 1 — Mise en place de Spring Boot Actuator

### Étape 1 — Ajouter la dépendance

Le fichier `pom.xml` contient `spring-boot-starter-actuator` et `spring-boot-starter-data-mongodb`.

### Étape 2 — Choisir les endpoints exposés

La configuration expose `health`, `info`, `metrics` et `loggers`. Elle active les détails de santé, les propriétés `info.app.*` et la transmission de l’état à Eureka avec `eureka.client.healthcheck.enabled=true`.

## Partie 2 — Lire l’état du microservice

### Étape 1 — Santé de Forecast Service

```powershell
curl.exe -i http://localhost:8086/actuator/health
```

`ForecastMongoHealthIndicator` exécute un `ping` sur MongoDB. Avec MongoDB et Eureka disponibles, on attend `UP` et HTTP 200. La réponse affiche le composant `forecastMongo`.

### Étape 2 — Provoquer une panne de MongoDB

1. Arrêter MongoDB en laissant Forecast Service et Eureka tourner.
2. Rappeler `/actuator/health`. On attend `DOWN` pour `forecastMongo` et HTTP 503 pour l’état global.
3. Dans le tableau de bord Eureka sur `http://localhost:8761`, vérifier que `SERVICE_FORECAST` passe à `DOWN` après la propagation de l’état. Un appel à la route de prévision pendant la panne doit également renvoyer HTTP 503.
4. Redémarrer MongoDB et vérifier le retour à `UP` dans Actuator et Eureka.

### Étape 3 — Informations du service

```powershell
curl.exe http://localhost:8086/actuator/info
```

La réponse affiche le nom, la version, la description et le nom de l’auteur. Le lien de l’instance dans Eureka mène à cette route.

### Étape 4 — Métriques

Dans `mongosh`, insérer une version d’exemple pour Tunis afin d’obtenir des réponses HTTP 200 sur les deux routes.

```javascript
use forecast
db.forecast_runs.insertOne({
  _id: "c604043f-181f-4789-beca-197207dab1d7",
  cityCode: "TUN",
  issuedAt: ISODate("2026-11-27T08:00:00Z"),
  hours: [{ validAt: ISODate("2026-11-27T09:00:00Z"), rainMm: 0, apparentC: 17 }]
})
```

```powershell
curl.exe http://localhost:8086/actuator/metrics
curl.exe http://localhost:8086/actuator/metrics/jvm.memory.used
1..3 | ForEach-Object { curl.exe http://localhost:8086/api/forecasts/TUN }
curl.exe http://localhost:8086/api/forecasts/TUN/runs
curl.exe http://localhost:8086/actuator/metrics/http.server.requests
curl.exe 'http://localhost:8086/actuator/metrics/http.server.requests?tag=status:200'
```

`COUNT` est le nombre de requêtes enregistrées depuis le démarrage. `MAX` indique en secondes la durée maximale observée dans la fenêtre de mesure. Le filtre `status:200` retient les réponses HTTP 200. Pour isoler la prévision courante, ajouter le filtre `&tag=uri:/api/forecasts/{city}` et appeler l’URL avec `curl.exe -g`.

Lors du test avec ces deux filtres, Actuator a mesuré `COUNT = 3` et `MAX = 0,168 s`.

### Vérifier le niveau des logs à chaud

```powershell
Invoke-RestMethod -Method Post -Uri 'http://localhost:8086/actuator/loggers/tn.esprit.service_forecast.ForecastController' -ContentType 'application/json' -Body '{"configuredLevel":"DEBUG"}'
curl.exe http://localhost:8086/api/forecasts/TUN
Invoke-RestMethod -Method Post -Uri 'http://localhost:8086/actuator/loggers/tn.esprit.service_forecast.ForecastController' -ContentType 'application/json' -Body '{}'
```

Le premier appel active le niveau `DEBUG`. L’appel à la prévision écrit un message dans la console. Le dernier appel rétablit le niveau hérité.

## Partie 5 — Santé des services Node.js et Python (travail en équipe)

### Tâche 1 — Service Node.js de l’équipe

Dans le projet Node.js, exposer `GET /health` et `GET /info`. Déclarer `healthCheckUrl` et `statusPageUrl` dans le client Eureka, puis vérifier le lien de l’instance dans le tableau de bord.

### Tâche 2 — Service Python de l’équipe

Dans le projet Python, exposer les mêmes routes. Déclarer `health_check_url` et `status_page_url` lors de l’enregistrement Eureka, puis vérifier les URL dans le registre.

## Rendu attendu

| État de MongoDB | Actuator | Eureka |
|---|---|---|
| Disponible | [Composant `forecastMongo` UP](captures/actuator-up.png) | [Instance UP](captures/eureka-up.png) |
| Arrêté | [Composant `forecastMongo` DOWN](captures/actuator-down.png) | [Instance DOWN](captures/eureka-down.png) |

Les captures ont été réalisées sur des ports de test séparés (Forecast sur 18080 et Eureka sur 18761).

Le rendu d’équipe inclut les vérifications de la partie 5 et les noms des autres membres.
