# Diagrammes de validation — MétéoSentinel

Ce dossier décrit la version intégrée du projet, à partir des configurations Docker et des classes présentes dans le dépôt. Il contient **24 diagrammes**, couvrant les quatre catégories demandées : architecture physique, architecture logique, cas d’utilisation et classes d’analyse.

[Consulter le dossier PDF complet](MeteoSentinel-Diagrammes-Complets.pdf) · [Galerie locale](index.html)

La galerie HTML fonctionne après téléchargement du dossier : ouvrir `index.html`. Sur GitHub, utiliser les PDF ou les images PNG. Le SVG permet un agrandissement sans perte ; les sources PlantUML restent modifiables.

| Périmètre | PDF | Responsabilité |
|---|---|---|
| General | [4 diagrammes](00-General/MeteoSentinel-General-Diagrammes.pdf) | Toute l’équipe |
| Forecast | [4 diagrammes](01-Forecast/MeteoSentinel-Forecast-Diagrammes.pdf) | Dhia Borzli |
| Activity | [4 diagrammes](02-Activity/MeteoSentinel-Activity-Diagrammes.pdf) | Mohamed Aziz Sayhi |
| Air-Quality | [4 diagrammes](03-Air-Quality/MeteoSentinel-Air-Quality-Diagrammes.pdf) | Kaouther Nalouti |
| DataHub | [4 diagrammes](04-DataHub/MeteoSentinel-DataHub-Diagrammes.pdf) | Toute l’équipe |
| Weather | [4 diagrammes](05-Weather/MeteoSentinel-Weather-Diagrammes.pdf) | Nour Maroufi |

## Lecture des quatre vues

- **Physique** : conteneurs, instances, réseau, ports et volumes. Le déploiement complet compte 25 conteneurs sur un hôte WSL2/Docker, dont deux instances pour chacun des six services métier. React est servi par le Gateway. Les bases ne sont pas répliquées.
- **Logique** : responsabilités, couches réellement présentes, appels REST synchrones et circulation des événements RabbitMQ. Eureka, Config Server et Keycloak portent les fonctions partagées.
- **Cas d’utilisation** : acteurs, opérations métier et autorisations. Les activités constituent un catalogue partagé ; leur publication est une action distincte du CRUD.
- **Classes d’analyse** : concepts métier, attributs et cardinalités. Ce sont des modèles d’analyse, pas une affirmation que chaque concept est une entité Java ou une table. Les contrats externes ne constituent pas des clés étrangères entre bases.

## Correspondance avec le code

| Périmètre | Sources principales | Persistance représentée |
|---|---|---|
| Général | `compose.yaml`, Gateway, realm Keycloak, `Documentation/Interactions.md` | Six bases métier + PostgreSQL Keycloak |
| Forecast | `ForecastRun`, `ForecastHour`, `ForecastController`, `ForecastEventRelay`, `ObservedContextInbox` | Documents `forecast_runs`, heures et événements embarqués ; `source_context` |
| Activity | `Activity`, `ActivityInput`, interfaces de services et `service/impl`, `QdrantActivityRepository`, `RecommendationServiceImpl`, `ActivityContextInbox`, `FileOutbox` | Collections Qdrant catalogue/contexte ; outbox fichier persistante |
| Air Quality | `AirQualityController.Input`, `MeasurementStore`, `SqlOutbox`, `SqlContextInbox` | MySQL : mesures JSON, outbox, contexte reçu |
| DataHub | `QualityController.Report`, `CheckResult`, `ClickHouseStore`, `EventArchive`, `DomainEvents.Event` | ClickHouse : contrôles et événements archivés ; reçus uniquement dans RabbitMQ |
| Weather | `WeatherController.Input`, `MeasurementStore`, `SqlOutbox`, `SqlContextInbox` | PostgreSQL : mesures JSON, outbox, contexte reçu |

Les données régionales représentent les coordonnées des 24 chefs-lieux. La collecte Open-Meteo est une commande Python manuelle extérieure aux conteneurs ; elle écrit via les API du Gateway. Forecast conserve les versions du fournisseur. DataHub reçoit les contrôles fournis par le collecteur ou un administrateur.

Les classes d’analyse `SeuilsActivite`, `EvaluationCreneaux`, `Creneau` et `ContexteSource` regroupent les valeurs de DTO ou d’objets JSON existants. Elles ne décrivent pas de nouvelles fonctionnalités. `PublicationActivite` correspond au contenu de `FileOutbox.Entry` ; la clé d’idempotence sert à dériver l’identifiant, sans champ supplémentaire stocké.

Le service User figure dans les vues générales. Les cinq dossiers détaillés correspondent à Forecast, Activity, Air Quality, DataHub et Weather ; aucun service Alert n’est déployé.

## Sources modifiables

Chaque dossier fournit les mêmes quatre noms : `01-architecture-physique`, `02-architecture-logique`, `03-cas-utilisation`, `04-classes-analyse`, aux formats `.puml`, `.svg` et `.png`.

Rendu des sources avec [PlantUML](https://plantuml.com/) :

```shell
java -jar plantuml.jar -charset UTF-8 -tsvg "*/*.puml"
```

Le manifeste `manifest.json` indexe les 24 sources. Les PDF regroupent les mêmes diagrammes, sans ajouter de fonctionnalités proposées au système existant.
