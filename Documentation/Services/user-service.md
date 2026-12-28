# User — Ahmed Ben Mahmoud

## Responsabilité et frontière métier

Gérer profils métier, villes favorites et consentements.. Propriété exclusive : `user_db` ; moteur **MariaDB**. Aucun accès direct d’un autre service à cette base.

## Données et justification

Profil applicatif indexé par subject Keycloak, préférences, favoris, consentement versionné et date de retrait. Aucun mot de passe.

MariaDB : relations profil/préférences/favoris, transactions et contraintes d’unicité. Même famille SQL que MySQL mais instance et credentials distincts.

Modèle logique : UserProfile(subject VARCHAR PK, displayName, consentVersion, consentAt); Preference(subject FK, activityType, maxWind, maxAqi); FavoriteCity(subject FK, cityCode).

## API disponible

Lecture métier : `GET /api/users/me`. Ressource CRUD : `/api/users/me`. Les quatre méthodes opèrent sur le profil identifié par le JWT.

## Messagerie

Événements publiés : PreferencesChanged et ProfileDeleted. Le service reçoit les accusés d’archivage de DataHub.
