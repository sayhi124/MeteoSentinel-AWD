# Weather — Nour Maroufi

## Responsabilité et frontière métier

Acquérir et historiser les conditions météo courantes.. Propriété exclusive : `weather_db` ; moteur **PostgreSQL**. Aucun accès direct d’un autre service à cette base.

## Données et justification

Snapshots horodatés, ville, coordonnées, température, vent, humidité, fournisseur, fetchedAt, qualityFlags.

PostgreSQL : contraintes, index ville/date et transactions pour snapshots et outbox. Aucune lecture interbase.

Modèle logique : WeatherSnapshot(id UUID PK, cityCode, fetchedAt, source); WeatherReading(snapshotId FK, temperatureC, windKmh, humidityPct).

## API disponible

Lecture métier : `GET /api/weather/{city}`. Ressource CRUD : `/api/weather/{city}/history`. POST et GET utilisent la collection. GET, PUT et DELETE utilisent la ressource suivie de son identifiant.

## Messagerie

Événements publiés : WeatherUpdated. Le service reçoit les accusés d’archivage de DataHub.
