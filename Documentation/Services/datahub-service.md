# DataHub — Toute l’équipe

## Responsabilité et frontière métier

Historiser les événements et produire des rapports de qualité et d’évaluation.. Propriété exclusive : `datahub_db` ; moteur **ClickHouse**. Aucun accès direct d’un autre service à cette base.

## Données et justification

Projections analytiques d’événements, provenance, contrôles de qualité, versions de prévision et références temporelles. Pas de données de profil directement identifiantes.

ClickHouse : stockage en colonnes et agrégats par ville/date/horizon sur événements append-only. Déduplication logique par eventId via ReplacingMergeTree et lecture FINAL/argMax pour les rapports ; pas de garantie d’unicité OLTP.

Modèle logique : EventLog(eventId UUID, eventType, occurredAt, source, aggregateId, schemaVersion, payload, receivedAt) ENGINE ReplacingMergeTree(receivedAt) ORDER BY eventId ; ForecastEvaluation(runId, validAt, horizonHours, variable, referenceKind, absError).

## API

L’API CRUD locale en mémoire prend en charge POST, GET (collection et UUID), PUT et DELETE pour `/api/datahub/events` et `/api/datahub/quality`. La création génère un identifiant s’il est omis. Les entrées invalides renvoient 400 et une ressource absente renvoie 404.

`/api/datahub/forecast-errors` reste planifié et renvoie 501. `/api/datahub/design` et Actuator sont également disponibles. Les erreurs utilisent le format structuré Problem Details.

## Appelants, appelés et échanges

Commun à toute l’équipe ; consomme WeatherUpdated / ForecastUpdated / AirQualityUpdated / AlertRaised / PreferencesChanged / RecommendationComputed ; aucun accès direct aux autres bases.

Synchrone OpenFeign : réponse immédiate nécessaire à la recommandation ou à la personnalisation. Charge utile : ville, dates, unités, provenance et horodatage ; préférences minimales. Asynchrone RabbitMQ : découpler ingestion, classification et analyse, sans bloquer une lecture utilisateur. Chaque événement suit `event-envelope-v1.schema.json`.

Panne : Acquittement RabbitMQ après écriture réussie ; redélivrance et déduplication logique, retry borné et quarantaine ; aucun rapport « complet » si des événements manquent.

## Projet et configuration

Projet Java 17/Spring Boot indépendant dans `Backend/datahub-service`. Les dépôts du CRUD local utilisent un stockage en mémoire et ne revendiquent pas la persistance ClickHouse. Le profil `databases` prépare le moteur prévu ; Docker reste à vérifier sur une machine équipée.
