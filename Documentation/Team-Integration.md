# Version intégrée de l'équipe

Version commune : `main` (préparée initialement dans `feature/team-integration`). Répertoire local : `D:\MeteoSentinel-Integration`.

## Origine et différences

| Branche distante examinée | Apport disponible |
|---|---|
| `main` | Socle initial, sept services, Eureka, Config Server, Gateway et interface cliente |
| `feature/activity-discovery-observability` | Enregistrement Eureka, deux instances Activity, health Qdrant, métriques et tests de cycle de vie |
| `feature/activity-crud-qdrant` | CRUD Activity persistant, architecture en couches, contrats synchrones/asynchrones et preuve des 23 tests réels |
| `dhia-forcast-service` | CRUD Forecast et historique MongoDB, Actuator, documentation OpenAPI, atelier Gateway, stratégie Random et captures de Dhia |
| `ahmed-datahub-service` | Même commit que `main` lors de l'intégration ; aucun CRUD DataHub supplémentaire publié |

Les commits des contributeurs sont conservés par fusion Git. Les fichiers Weather/DataHub non publiés du répertoire de travail Activity ne sont pas inclus.

## Ajustements nécessaires à la fusion

- Forecast utilise le parent commun Spring Boot 3.5.16 / Spring Cloud 2025.0.1, au lieu du projet autonome Boot 4. Ses traitements CRUD sont conservés ; les imports Actuator et la propriété MongoDB sont adaptés.
- Noms et ports communs : Eureka `8762`, Gateway `8180`, Forecast `forecast-service:8212`, Activity `activity-service:8216`, DataHub `datahub-service:8217`.
- Un seul Gateway partagé : `Backend/api-gateway`. Le dossier `Backend/forecast-service/api-gateway` reste une archive autonome de l'atelier, pas un second composant à démarrer pour cette version.
- La configuration Swagger du Gateway expose Activity et Forecast. DataHub ne fournit pas encore d'API métier documentée.
- Le profil `random` applique Random uniquement à Forecast ; Activity et DataHub gardent Round Robin. Les logs indiquent la classe réellement sélectionnée et la destination des requêtes.
- Le profil `integration` du Gateway et de DataHub permet le test local sans Config Server ; le démarrage normal conserve Config Server. Le test est local sans Keycloak. Le profil `secure` et les validations JWT restent disponibles ; ils ne sont pas validés par ce test local.

## Lancer la vérification complète sous Windows

Prérequis : Java 17, Maven, Python 3, réseau pour la première installation des dépendances. Les binaires natifs officiels sont téléchargés dans `.tools`, avec contrôle SHA256. L'archive MongoDB est volumineuse.

```powershell
cd D:\MeteoSentinel-Integration
mvn -B -ntp verify
python scripts/setup-integration-databases.py
python scripts/verify-team-integration.py
```

Le test démarre de vrais processus Eureka, Gateway, Activity, deux Forecast, DataHub, MongoDB et Qdrant. Il vérifie les CRUD via le Gateway, le portail Swagger et les stratégies de répartition. Il utilise des bases isolées sur `27028` et `6343/6344`, puis arrête ses propres processus. Les ports occupés entraînent un arrêt du test sans arrêter les applications existantes.

Les rapports et logs sont enregistrés dans `.run/team-integration-<date>`. La collection Postman de cette version est dans `Documentation/Integration/Team-Integration.postman_collection.json`.

## État fonctionnel réel

Activity et Forecast disposent d'un CRUD implémenté. DataHub est présent, enregistré dans Eureka et routable, mais son métier renvoie encore 501. Il faudra intégrer les vrais commits DataHub dès leur publication. Les autres services restent au niveau de leurs branches publiées. Les échanges RabbitMQ et le calcul complet de recommandations ne sont pas validés dans cette intégration.

Les captures historiques de Dhia sont conservées comme traces de son atelier ; elles ne remplacent pas le rapport de test de cette version intégrée. Les anciens scripts de validation S4 contrôlent le squelette initial et ne décrivent plus le CRUD Forecast ; utiliser le script d'intégration ci-dessus pour cette branche.
