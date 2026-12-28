# Air Quality — Kaouther Nalouti

## Responsabilité et frontière métier

Fournir la pollution prévue et son indice documenté.. Propriété exclusive : `air_quality_db` ; moteur **MySQL**. Aucun accès direct d’un autre service à cette base.

## Données et justification

Mesures modélisées AQI avec échelle documentée, PM2.5, PM10, ozone, date de validité et provenance CAMS/Open-Meteo.

MySQL : séries structurées, contraintes et index ville/validAt. AQI européen conservé comme indice fournisseur ; ne pas le présenter comme classe officielle du projet.

Modèle logique : AirQualitySnapshot(id UUID PK, cityCode, validAt, fetchedAt, source); PollutantReading(snapshotId FK, europeanAqi, pm25, pm10, ozone).

## API disponible

Lecture métier : `GET /api/air-quality/{city}`. Ressource CRUD : `/api/air-quality/{city}/history`. POST et GET utilisent la collection. GET, PUT et DELETE utilisent la ressource suivie de son identifiant.

## Messagerie

Événements publiés : AirQualityUpdated. Le service reçoit les accusés d’archivage de DataHub.
