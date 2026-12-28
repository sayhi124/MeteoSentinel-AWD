# Météo réelle pour les 24 gouvernorats

## Parcours dans l’application

Ouvrir `http://localhost:8180/`. Avant connexion, ni menu latéral ni sélecteur de gouvernorat ne sont affichés. Après connexion, le sélecteur « Gouvernorat » contient les 24 gouvernorats. Il change la localisation de la météo, de la qualité de l’air et des prévisions affichées. Les heures sont affichées dans le fuseau `Africa/Tunis`.

« Créer un compte » ouvre le formulaire Keycloak. Les comptes nouvellement inscrits reçoivent le rôle `student`, sans rôle `admin`. Après connexion, le menu latéral donne accès aux activités, données, préférences, appels entre services et mises à jour reçues. Un étudiant gère les activités et son propre profil ; les écritures météo, prévisions, air et contrôles qualité sont réservées aux administrateurs.

Dans « Trouver une activité », saisir une envie et un seuil d’AQI. Les propositions utilisent la similarité du texte et vérifient séparément les critères météo. L’évaluation issue des mises à jour lit le contexte reçu par RabbitMQ, avec un seuil AQI de 50. Ce résultat n’est pas une garantie de sécurité.

Dans « Appels entre services », choisir une action et, si nécessaire, une activité. Le premier service appelle le second par HTTP et attend sa réponse. « Mises à jour reçues » montre le contexte persistant des consommateurs et les archives DataHub. Ces deux pages distinguent les appels synchrones et le traitement asynchrone.

## Nature et couverture des données

Les données proviennent des API [météo](https://open-meteo.com/en/docs), [qualité de l’air](https://open-meteo.com/en/docs/air-quality-api) et [géocodage](https://open-meteo.com/en/docs/geocoding-api) d’Open-Meteo. Elles sont issues de modèles météorologiques et CAMS, pas de valeurs aléatoires ni nécessairement de stations physiques. Le géocodage repose sur [GeoNames](https://www.geonames.org/).

Chaque gouvernorat est représenté par les coordonnées de son chef-lieu. Une prévision ponctuelle n’est pas une moyenne du territoire entier. Deux localités proches peuvent utiliser une même maille du modèle et avoir les mêmes valeurs. Les coordonnées et identifiants GeoNames sont dans `Frontend/src/data/governorates.json`.

L’import initial a créé ou retrouvé, pour chaque gouvernorat, une observation météo PostgreSQL, un relevé d’air MySQL, une version de prévisions MongoDB et un contrôle ClickHouse `OPEN_METEO_SOURCE_COMPLETE`. Ce contrôle vérifie la présence des trois sources, pas l’exactitude future de la prévision. Les heures de prévision utilisent la température ressentie, les précipitations et le vent prévus.

Le champ `issuedAt` des versions importées correspond à l’heure de récupération de cette version. Il ne prétend pas donner l’heure de lancement du modèle, que cette réponse fournisseur ne fournit pas. La météo et l’air conservent leur propre date de validité, distincte de la date d’enregistrement dans le service.

Les préférences restent dans MariaDB et le catalogue des activités et son contexte dans Qdrant. L’import ne détourne pas ces tables pour y dupliquer de fausses observations météorologiques.

Attribution : [Open-Meteo](https://open-meteo.com/) / [CAMS](https://atmosphere.copernicus.eu/) / [GeoNames](https://www.geonames.org/), données sous [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).

## Actualiser les données enregistrées

La plateforme doit être démarrée et `.env` doit contenir le secret du client d’ingestion. Aucun secret ne doit être poussé dans Git.

```shell
python scripts/provision-keycloak.py
python scripts/import-tunisia-weather.py
```

La première commande synchronise notamment l’inscription, le rôle initial et les mappers de tokens sur un realm déjà importé. Le mapper `Subject (sub)` est nécessaire aux profils liés à l’identité ; la validation du JWT n’est pas désactivée pour contourner son absence.

L’import télécharge de nouvelles réponses fournisseur, contrôle les 24 localisations avant la première écriture, puis écrit via les API métier authentifiées. Les outbox et événements habituels continuent donc de fonctionner. Il refuse les valeurs absentes/non finies, les unités inattendues et les données courantes trop anciennes ; aucune valeur fictive n’est utilisée en remplacement.

Les réponses brutes et le cache sont dans `.run/open-meteo-tunisia/latest.json`. Le bilan de lecture après écriture est dans `Documentation/Data/Tunisia-Import-Report.json`. `--fetch-only` télécharge et valide sans écrire ; `--use-cache` reprend la réponse locale tant qu’elle satisfait les contrôles de fraîcheur.

Le bouton « Actualiser les données affichées » relit la base ; il ne lance pas une collecte externe. L’import est une commande explicite, pas un abonnement ni un traitement récurrent installé à l’insu de l’utilisateur.

## Vérification

`scripts/verify-tunisia-ui.cjs` utilise Chrome pour vérifier les 24 sélections, l’inscription réelle, les rôles, les formulaires CRUD, les recommandations, les appels entre services et les événements reçus. Il crée des ressources temporaires distinctes des données du fournisseur, puis les supprime. Les résultats et captures sont dans `Documentation/Evidence/Tunisia-Frontend/`.

Le compte temporaire de test d’inscription doit être supprimé de Keycloak après la recette ; ses préférences et son activité sont supprimées dans le parcours testé. Aucun token ni mot de passe n’est enregistré dans le rapport public.
