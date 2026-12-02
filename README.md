# MétéoSentinel — Validation 1 / AWD

**Version intégrée : `main`.** [Comparaison des branches et configuration commune](Documentation/Team-Integration.md), [Gateway, Swagger et preuves de test](Documentation/API-Gateway-Workshop.md). Activity et Forecast disposent de CRUD persistants ; DataHub reste au niveau du socle publié. Les paragraphes S4 ci-dessous décrivent la livraison historique initiale.

Une plateforme de choix d’activités et de créneaux expliqués à partir de météo, qualité de l’air et préférences. **S4 : conception et projets initialisés, pas un produit terminé.** Le métier commence après validation de l’enseignant. Les routes métier retournent volontairement **501 Not Implemented** ; le portail montre la conception et l’état réel des services.

## Équipe et données exclusives

|Membre|Microservice|Moteur prévu|
|---|---|---|
|Nour Maroufi|Weather|PostgreSQL|
|Dhia Borzli|Forecast|MongoDB|
|Mohamed Hedi Bejaoui|Alert|Redis|
|Kaouther Nalouti|Air Quality|MySQL|
|Ahmed Ben Mahmoud|User|MariaDB|
|Mohamed Aziz Sayhi|Activity|Qdrant (vectoriel)|
|Toute l’équipe|DataHub|ClickHouse|

Nom du projet : MétéoSentinel. Six services individuels et un service commun DataHub.

## Structure

```
Backend/                  7 projets métier + Gateway + Eureka + Config Server
Frontend/                 portail React de conception
Documentation/
  Presentation/           présentation PPTX/PDF
  Diagrams/               architecture globale, UML et séquences
  Services/               modèles, API, échanges et pannes de chaque service
  Evaluation/             vérifications techniques
README.md
```

## Architecture

React → Spring Cloud Gateway → services Spring Boot. Eureka : découverte ; Config Server : configuration ; Keycloak : identité/JWT ; OpenFeign : REST ; RabbitMQ : événements. Chaque service possède son propre moteur et ses credentials. [Architecture complète](Documentation/Architecture.md) · [Diagramme global](Documentation/Diagrams/architecture-globale.png) · [Source modifiable](Documentation/Diagrams/architecture-globale.mmd) · [Interactions et pannes](Documentation/Interactions.md).

Activity utilise Qdrant pour la similarité sémantique du catalogue ; la pertinence vectorielle est distincte des contraintes météo numériques. DataHub commun utilise ClickHouse pour la traçabilité et les agrégats. Ces fonctions sont conçues, pas développées au stade S4.

## Lancement local — Windows / PowerShell

Pour le travail du chapitre 4 sur **Activity Service** : [découverte Eureka et observabilité](Documentation/Activity-Discovery-Observability.md). Le laboratoire démarre deux instances Activity, un registre Eureka et Qdrant réel, avec une vérification automatisée des pannes et de la reprise.

Prérequis : JDK 17, Maven 3.6.3+, Node 22 pour reconstruire le portail, accès initial à Maven Central et npm.

```powershell
cd Frontend
npm ci
npm run build
cd ..
mvn -B -ntp verify
powershell -ExecutionPolicy Bypass -File scripts/start.ps1 -SkipBuild
```

Ouvrir **http://127.0.0.1:8180**. Config Server : 8889 ; Eureka : 8762 ; services : 8211–8217. Les processus sont liés à 127.0.0.1. Le profil local est sans authentification et sans bases externes : il prouve uniquement démarrage, configuration et routage. Il ne prétend pas simuler le métier.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/verify.ps1
powershell -ExecutionPolicy Bypass -File scripts/stop.ps1
```

Laisser 30–90 secondes au démarrage et à l’enregistrement Eureka. Les journaux sont dans `.run/` et exclus de Git. Le script stop vérifie le chemin exact du JAR avant d’arrêter un processus.

## Environnement Docker prévu

`compose.yaml` prépare sept bases dédiées, RabbitMQ et Keycloak. Copier `.env.example` vers `.env`, remplir tous les secrets localement, puis `docker compose config` et `docker compose up --build`. Les profils `secure,databases` activent JWT et configuration des bases prévues ; les adaptateurs métier restent à développer. Le profil local ne prouve pas les connexions de ces moteurs. **Docker n’était pas installé sur la machine de préparation : le démarrage Compose n’est pas revendiqué comme vérifié.**

## Documentation et suivi

[Présentation](Documentation/Presentation/MeteoSentinel-Validation1.pptx) · [PDF](Documentation/Presentation/MeteoSentinel-Validation1.pdf) · [Dossier technique](Documentation/Dossier-Technique.pdf) · [Tâches](TASKS.md) · [Organisation Git](Documentation/Organisation-Git.md).

Les modèles, API et communications sont décrits pour la phase de conception. Les fonctionnalités métier, la recherche vectorielle et les traitements asynchrones seront intégrés après validation.

## Références techniques

[Spring Cloud](https://spring.io/projects/spring-cloud/) · [Keycloak](https://www.keycloak.org/securing-apps/overview) · [Open-Meteo](https://open-meteo.com/en/docs) · [RabbitMQ](https://www.rabbitmq.com/docs/reliability) · [Qdrant](https://qdrant.tech/documentation/) · [ClickHouse](https://clickhouse.com/docs/).

## État de vérification du rendu

Le dépôt est public, les fichiers de présentation et le diagramme sont accessibles sans authentification, et les vérifications Maven/React réussissent dans GitHub Actions. Les sept tickets de revue sont dans [Issues](https://github.com/sayhi124/MeteoSentinel-AWD/issues). [Texte de dépôt Blackboard](Documentation/Blackboard-Rendu.txt).
