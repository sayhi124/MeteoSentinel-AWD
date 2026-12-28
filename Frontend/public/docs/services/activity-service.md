# Activity — Mohamed Aziz Sayhi

## Responsabilité et frontière métier

Classer les créneaux selon météo, air et préférences.. Propriété exclusive : `activity_db` ; moteur **Qdrant (vectoriel)**. Aucun accès direct d’un autre service à cette base.

## Données et justification

Catalogue d’activités et embeddings sémantiques avec modèle/dimension/version ; payload explicatif ; candidats et contexte météo utilisés à la requête.

Qdrant : recherche vectorielle filtrée sur catalogue d’activités. Le vecteur compare préférences/descriptions ; les contraintes météo/AQI sont contrôlées ensuite sur les données numériques. Aucun score vectoriel présenté comme une probabilité de sécurité.

Modèle logique : Collection activity_catalog : point UUID, vector[384] normalisé avec modèle paraphrase-multilingual-MiniLM-L12-v2 version figée, payload {activityCode,title,description,embeddingVersion,minAge?,tags}. Dimension/modèle à vérifier avant ingestion, toute migration utilise une nouvelle collection. Les résultats météo ne sont pas stockés comme vérité vectorielle.

## API disponible

Lecture métier : `GET /api/activities/{id}`. Ressource CRUD : `/api/activities`. POST et GET utilisent la collection. GET, PUT et DELETE utilisent la ressource suivie de son identifiant.

## Messagerie

Événements publiés : ActivityPublished. Le service reçoit les accusés d’archivage de DataHub. La publication explicite utilise POST /api/activities/{id}/publish avec Idempotency-Key.
