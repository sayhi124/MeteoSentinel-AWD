# DataHub — Toute l’équipe

## Responsabilité et frontière métier

Historiser les événements et produire des rapports de qualité et d’évaluation.. Propriété exclusive : `datahub_db` ; moteur **ClickHouse**. Aucun accès direct d’un autre service à cette base.

## Données et justification

Projections analytiques d’événements, provenance, contrôles de qualité, versions de prévision et références temporelles. Pas de données de profil directement identifiantes.

ClickHouse : stockage en colonnes et agrégats par ville/date/horizon sur événements append-only. Déduplication logique par eventId via ReplacingMergeTree et lecture FINAL/argMax pour les rapports ; pas de garantie d’unicité OLTP.

Modèle logique : EventLog(eventId UUID, eventType, occurredAt, source, aggregateId, schemaVersion, payload, receivedAt) ENGINE ReplacingMergeTree(receivedAt) ORDER BY eventId ; ForecastEvaluation(runId, validAt, horizonHours, variable, referenceKind, absError).

## API disponible

Lecture métier : `GET /api/datahub/events`. Ressource CRUD : `/api/datahub/quality`. POST et GET utilisent la collection. GET, PUT et DELETE utilisent la ressource suivie de son identifiant.

## Messagerie

Événements publiés : EventArchived. DataHub archive les messages dans ClickHouse et adresse un accusé à chaque producteur.
