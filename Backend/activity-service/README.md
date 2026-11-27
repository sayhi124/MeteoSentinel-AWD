# Activity Service

Responsable : **Mohamed Aziz Sayhi**. Base exclusive prévue : `activity_db`.

Classer les créneaux selon météo, air et préférences.

Projet Spring Boot initialisé. Ce squelette compile et démarre ; le métier renvoie volontairement 501 jusqu’à validation de conception. Modèles Java dans `src/main/java/tn/esprit/meteosentinel/model`. Contrats, base justifiée, API, interlocuteurs et pannes : [fiche individuelle](../../Documentation/Services/activity-service.md).

Port local : 8216. GET `/actuator/health` et `/api/activities/design`. Lancement depuis la racine avec `scripts/start.ps1`.

Base prévue : **Qdrant (vectoriel)**, exclusive au service. Le mode local démarre sans base externe, sans persistance et sans simulation métier. Le profil `databases` charge la configuration de la base prévue. Keycloak est activé avec le profil `secure` ; le mode local est explicitement sans authentification et lié à 127.0.0.1. L'état `databaseConnected:false` indique qu'aucun adaptateur métier n'a encore été validé.

## Chapitre 4 — découverte et observabilité

Le service expose health, info et metrics, transmet sa santé à Eureka et possède une sonde Qdrant réelle. Le profil `discovery-lab` permet deux instances locales, la modification du niveau des logs, l'inspection du cache et un appel OpenFeign par nom logique.

Depuis la racine :

```powershell
mvn -B -ntp -pl Backend/activity-service,Backend/eureka-server -am verify
python scripts/activity-discovery-lab.py start
python scripts/activity-discovery-lab.py verify
```

[Configuration, tests de panne et cycle de vie](../../Documentation/Activity-Discovery-Observability.md). Le laboratoire utilise Eureka 8761 et Activity 8216/8218. Le démarrage normal conserve l'infrastructure du projet sur 8762. Les sondes Qdrant prouvent disponibilité et accès, sans ajouter la recherche métier.
