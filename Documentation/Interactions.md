# Échanges entre les services

Toutes les routes ci-dessous sont des lectures HTTP. La passerelle et les clients Spring découvrent les instances dans Eureka. Le client relaie le jeton au service appelé et conserve les erreurs d’accès et d’absence de ressource. Un circuit breaker Resilience4j est associé à chaque destination. Les commandes CRUD ne sont pas rejouées automatiquement.

| Appelant | Route de l’appelant | Fournisseur et ressource lue |
|---|---|---|
| Weather | `/api/weather/{city}/air-quality` | Air Quality, mesure courante |
| Forecast | `/api/forecasts/{city}/observed` | Weather, observation courante |
| Air Quality | `/api/air-quality/{city}/forecast` | Forecast, dernière prévision |
| Air Quality | `/api/air-quality/{city}/quality-reports` | DataHub, rapports concernant la ville |
| Activity | `/api/activities/{id}/forecast?city=TUNIS` | Forecast, prévisions horaires |
| Activity | `/api/activities/{id}/preferences` | User, profil du sujet authentifié |
| Activity | `/api/activities/{id}/weather-assessment?city=TUNIS` | Weather, conditions comparées aux seuils de l’activité |
| User | `/api/users/me/activities/{id}` | Activity, fiche du catalogue |
| DataHub | `/api/datahub/sources/activities/{id}` | Activity, fiche source |

## RabbitMQ

L’exchange durable `meteo.events` distribue les messages. Weather, Air Quality et User enregistrent l’événement dans une outbox SQL dans la transaction du CRUD. Forecast conserve les événements immuables en attente dans le document MongoDB à la création, la modification et la suppression, puis retire chaque événement après confirmation du broker. Une suppression masque immédiatement une prévision, y compris si sa publication est encore en attente.

Activity conserve son opération explicite `POST /api/activities/{id}/publish`, avec l’en-tête `Idempotency-Key`. Le fichier d’outbox persiste sur le volume partagé des instances Activity.

| Producteur | Événement | Récepteur |
|---|---|---|
| Weather | `WeatherUpdated` | DataHub, Forecast (contexte météo), Activity (évaluation) |
| Forecast | `ForecastUpdated`, `ForecastDeleted` | DataHub, Air Quality (contexte), Activity (évaluation) |
| Air Quality | `AirQualityUpdated` | DataHub, Weather (contexte air), Activity (évaluation) |
| User | `PreferencesChanged`, `ProfileDeleted` | DataHub |
| Activity | `ActivityPublished` | DataHub, User (contexte reçu) |
| DataHub | `EventArchived` | Service à l’origine de l’événement |

DataHub enregistre le message dans ClickHouse, émet un accusé applicatif routé au producteur et acquitte la livraison RabbitMQ après confirmation de cette publication. Chaque service source journalise l’accusé. Un événement redélivré garde le même identifiant. La lecture `GET /api/datahub/events` utilise `FINAL` pour dédupliquer les événements archivés. Une redélivrance peut produire plusieurs lignes de journal pour un même accusé. Les messages qui épuisent les tentatives du consommateur rejoignent sa file de quarantaine.

## Données actuelles après une mutation historique

Les événements Weather/Air Quality portent `payload.id` (ligne modifiée ou supprimée), `operation`, `currentAvailable` et, si une valeur courante subsiste, `measurement`. Ce dernier objet représente la lecture courante effective du gouvernorat : son identifiant peut différer de la ligne supprimée. La suppression d’un relevé récent permet donc aux consommateurs de retrouver le relevé précédent au lieu de conclure à tort que toutes les données ont disparu. Une mutation historique ne remplace pas non plus le contexte courant par une observation plus ancienne.

Les événements Forecast sont conservés par version dans Activity. Un événement `ForecastDeleted` marque cette version supprimée ; la version restante la plus récente peut alors alimenter l’évaluation.

## Recommandations

- `GET /api/activities/search?q=...` : recherche sémantique avec de vrais embeddings multilingues.
- `GET /api/activities/recommendations?city=TUNIS&q=...&maxAqi=50` : Activity consulte Forecast et Air Quality en HTTP pour les candidats du catalogue.
- `GET /api/activities/{id}/recommendations?city=TUNIS&maxAqi=50` : même vérification pour une activité.
- `GET /api/activities/{id}/cached-assessment?city=TUNIS` : contexte reçu par RabbitMQ ; valeur persistée dans Qdrant, seuil AQI 50. Une évaluation absente ou devenue ancienne peut être recalculée à la lecture à partir de ce contexte local, sans transformer cette lecture en nouvel appel aux services source.

Deux instances Eureka ne signifient pas que deux instances doivent traiter simultanément chaque message. Les files créées par `addQueue` utilisent un consommateur actif et un second disponible en relève pour ordonner les projections ; la file historique Activity vers DataHub reste une file durable partagée.
