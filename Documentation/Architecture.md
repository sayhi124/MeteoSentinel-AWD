# Architecture intégrée — Version finale

Frontend React → Spring Cloud Gateway → six services métier Spring Boot. Eureka est l’annuaire des instances. Config Server fournit configuration centralisée, sans secrets dans Git. Keycloak gère OIDC/PKCE et émet les JWT ; Gateway et services valident signature, émetteur, expiration, audience puis les autorisations du métier. Keycloak ne fait pas transiter chaque requête métier. Les bases sont exclusives, une par service, avec credentials et réseaux isolés.

Spring Boot 3.5.16 / Java 17 / Spring Cloud 2025.0.1. Ces versions Boot/Cloud appartiennent à la même ligne compatible : https://spring.io/projects/spring-cloud/ . OpenFeign pour les contrats REST ; RabbitMQ pour les événements ; Docker Compose pour l’environnement cible.

## Services, bases et responsables

- Weather : Nour Maroufi — **PostgreSQL**, `weather_db`.
- Forecast : Dhia Borzli — **MongoDB**, `forecast_db`.
- Air Quality : Kaouther Nalouti — **MySQL**, `air_quality_db`.
- User : Ahmed Ben Mahmoud — **MariaDB**, `user_db`.
- Activity : Mohamed Aziz Sayhi — **Qdrant (vectoriel)**, collections `activity_catalog_v1` et `activity_context_v1`.
- DataHub : Toute l’équipe — **ClickHouse**, `datahub_db`.

## Exécution

Chaque service métier dispose d’une image Docker et d’une base dédiée. Eureka et Spring Cloud LoadBalancer sélectionnent les instances, et Resilience4j interrompt temporairement les appels en échec. Le realm meteosentinel fournit les jetons validés par la passerelle et les services.

[Contrats HTTP et RabbitMQ](Interactions.md) · [Lancement et recette](../README.md)


## Diagrammes finaux

[24 diagrammes et sources](Diagrams/Validation-Architecture/README.md) : architectures physique et logique, cas d’utilisation et classes d’analyse. Le déploiement comprend 25 conteneurs, dont deux instances de chaque service métier. React est servi par le Gateway ; le collecteur météo Python est une commande extérieure à Docker.

Les bases métier sont PostgreSQL, MongoDB, MySQL, MariaDB, Qdrant et ClickHouse. Keycloak possède son propre PostgreSQL. Le worker MiniLM fournit des vecteurs de 384 dimensions ; les contextes et évaluations Activity restent des payloads Qdrant sans vecteur.
