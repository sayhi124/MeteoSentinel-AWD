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

L’exchange durable `meteo.events` distribue les messages. Weather, Air Quality et User enregistrent l’événement dans une outbox SQL dans la transaction du CRUD. Forecast marque le document MongoDB à la création d’une version et retire le marqueur après confirmation du broker. Une suppression masque immédiatement une prévision, y compris si sa publication est encore en attente.

Activity conserve son opération explicite `POST /api/activities/{id}/publish`, avec l’en-tête `Idempotency-Key`. Le fichier d’outbox persiste sur le volume partagé des instances Activity.

| Producteur | Événement | Récepteur |
|---|---|---|
| Weather | `WeatherUpdated` | DataHub |
| Forecast | `ForecastUpdated` | DataHub |
| Air Quality | `AirQualityUpdated` | DataHub |
| User | `PreferencesChanged`, `ProfileDeleted` | DataHub |
| Activity | `ActivityPublished` | DataHub |
| DataHub | `EventArchived` | Service à l’origine de l’événement |

DataHub enregistre le message dans ClickHouse, émet un accusé applicatif routé au producteur et acquitte la livraison RabbitMQ après confirmation de cette publication. Chaque service source journalise l’accusé. Un événement redélivré garde le même identifiant. La lecture `GET /api/datahub/events` utilise `FINAL` pour dédupliquer les événements archivés. Une redélivrance peut produire plusieurs lignes de journal pour un même accusé. Les messages qui épuisent les tentatives du consommateur rejoignent sa file de quarantaine.
