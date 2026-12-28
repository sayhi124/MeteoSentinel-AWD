# Forecast — Dhia Borzli

## Responsabilité et frontière métier

Servir les prévisions horaires et préserver leurs versions.. Propriété exclusive : `forecast_db` ; moteur **MongoDB**. Aucun accès direct d’un autre service à cette base.

## Données et justification

Runs immuables de prévision, heures imbriquées, issuedAt si disponible, fetchedAt, variable, horizon, provenance.

MongoDB : document ForecastRun avec tableau hours ; index unique ville/source/version, TTL seulement sur caches, jamais sur références évaluées.

Modèle logique : ForecastRun(_id, cityCode, issuedAt?, fetchedAt, source, hours:[{validAt,temperatureC,windKmh,rainMm,rainProbabilityPct}]).

## API disponible

Lecture métier : `GET /api/forecasts/{city}`. Ressource CRUD : `/api/forecasts/{city}/runs`. POST et GET utilisent la collection. GET, PUT et DELETE utilisent la ressource suivie de son identifiant.

## Messagerie

Événements publiés : ForecastUpdated. Le service reçoit les accusés d’archivage de DataHub.
