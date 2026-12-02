# Activity Service

Responsable : **Mohamed Aziz Sayhi**. Base exclusive : **Qdrant**, collection `activity_catalog_v1`.

Classer les créneaux selon météo, air et préférences.

CRUD d'activités persisté dans Qdrant : création, lecture unitaire, liste paginée, modification et suppression sous `/api/activities`. Une activité définit catégorie, durée, description, tags et limites de température, vent et pluie. La recherche sémantique et les recommandations restent planifiées et renvoient 501.

[Organisation Controller / Service / Repository](STRUCTURE.md). [Rapport des 23 vérifications réelles de persistance](evidence/crud-persistence-verification.json).

Port local : 8216. GET `/actuator/health` et `/api/activities/design`. Lancement depuis la racine avec `scripts/start.ps1`.

Le CRUD requiert Qdrant (`QDRANT_URL`, défaut `http://127.0.0.1:6333`) et ne dispose pas de repli en mémoire. Les points stockent les attributs dans leur payload ; aucun embedding artificiel n'est créé. Keycloak est activé avec le profil `secure` ; les écritures exigent `activity.write`. Le mode local sans authentification est lié à 127.0.0.1. Les métadonnées historiques de `/design` décrivent encore la conception initiale et ne constituent pas une sonde de connexion ; utiliser `/actuator/health` avec la sonde Qdrant activée.

## Vérifier le CRUD et la persistance

```powershell
mvn -B -ntp -pl Backend/activity-service -am verify
python scripts/activity-discovery-lab.py setup
python Backend/activity-service/scripts/verify-crud-persistence.py
```

Le script Windows lance une véritable base isolée sur 6343/6344 et Activity sur 8226, vérifie les payloads, redémarre les processus et contrôle que modifications et suppressions persistent. Il teste aussi les erreurs 400/404/503, puis arrête uniquement ses propres processus. Les données existantes ne sont pas modifiées.

## Contrats d'intégration

`GET /api/activities/{id}/weather-assessment?city=TUNIS` utilise OpenFeign vers `weather-service` ; le service distant doit fournir le contrat attendu. Le profil additionnel `activity-app` active `POST /api/activities/{id}/publish` (en-tête `Idempotency-Key`) et le relais RabbitMQ avec stockage local durable. Les paramètres RabbitMQ sont fournis par variables d'environnement. Une confirmation du broker ne signifie pas que le consommateur a traité l'événement. Ces intégrations restent à vérifier de bout en bout avec les propriétaires des services ; cette branche n'ajoute aucun adaptateur Weather ou DataHub.

## Chapitre 4 — découverte et observabilité

Le service expose health, info et metrics, transmet sa santé à Eureka et possède une sonde Qdrant réelle. Le profil `discovery-lab` permet deux instances locales, la modification du niveau des logs, l'inspection du cache et un appel OpenFeign par nom logique.

Depuis la racine :

```powershell
mvn -B -ntp -pl Backend/activity-service,Backend/eureka-server -am verify
python scripts/activity-discovery-lab.py start
python scripts/activity-discovery-lab.py verify
```

[Configuration, tests de panne et cycle de vie](../../Documentation/Activity-Discovery-Observability.md). Le laboratoire utilise Eureka 8761 et Activity 8216/8218. Le démarrage normal conserve l'infrastructure du projet sur 8762. Les sondes Qdrant prouvent disponibilité et accès, sans ajouter la recherche métier.
