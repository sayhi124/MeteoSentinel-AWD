# MétéoSentinel

Plateforme de consultation météo et de recherche d’activités pour les **24 gouvernorats tunisiens**. Elle réunit six microservices Spring Boot, chacun avec sa persistance, derrière un Gateway sécurisé par Keycloak. Les services échangent des requêtes REST synchrones et des événements RabbitMQ.

**Version finale intégrée** : catalogue et recommandations d’activités, météo réelle, prévisions horaires, qualité de l’air, préférences utilisateur, contrôles qualité et archives d’événements.

[Bilan de la livraison finale](Documentation/Final-Version.md)

## Diagrammes et documentation

- [Dossier final des 24 diagrammes — PDF](Documentation/Diagrams/Validation-Architecture/MeteoSentinel-Diagrammes-Complets.pdf)
- [Index : vues générales et diagrammes par microservice](Documentation/Diagrams/Validation-Architecture/README.md)
- [Architecture globale](Documentation/Diagrams/architecture-globale.png)
- [Architecture et déploiement](Documentation/Architecture.md)
- [Échanges synchrones et asynchrones](Documentation/Interactions.md)
- [Guide utilisateur et données réelles](Documentation/Tunisia-Weather-Guide.md)
- [Comparaison avec les TP](Documentation/TP-Methodology-Comparison.md)
- [Rapports de vérification](Documentation/Evidence/Tunisia-Frontend/README.md)

Les diagrammes finaux couvrent les architectures physique et logique, les cas d’utilisation et les classes d’analyse : quatre diagrammes généraux et quatre pour chacun des cinq services demandés. User apparaît dans les vues générales. Les présentations S4 conservées dans `Documentation/Presentation` décrivent la remise précédente ; les diagrammes finaux décrivent l’implémentation intégrée actuelle.

## Services et responsabilités

| Service | Responsabilité | Base | Ressource CRUD | Référent |
|---|---|---|---|---|
| Weather | Observations et historique météo | PostgreSQL | `/api/weather/{city}/history` | Nour Maroufi |
| Forecast | Versions de prévisions horaires | MongoDB | `/api/forecasts/{city}/runs` | Dhia Borzli |
| Air Quality | Indice européen AQI, PM2.5, PM10 | MySQL | `/api/air-quality/{city}/history` | Kaouther Nalouti |
| User | Préférences liées au sujet du JWT | MariaDB | `/api/users/me` | Ahmed Ben Mahmoud |
| Activity | Catalogue, recherche vectorielle, créneaux et publication | Qdrant | `/api/activities` | Mohamed Aziz Sayhi |
| DataHub | Contrôles et archivage des événements | ClickHouse | `/api/datahub/quality` | Toute l’équipe |

Membres : Ahmed Ben Mahmoud, Dhia Borzli, Mohamed Hedi Bejaoui, Kaouther Nalouti, Nour Maroufi et Mohamed Aziz Sayhi.

Pour les collections, `POST` crée une ressource et renvoie son URL dans `Location`. `GET` lit la collection ; `GET`, `PUT` et `DELETE` sur `/{id}` agissent sur une ressource. Pour User, les opérations utilisent `/me` et le sujet JWT identifie le profil. Activity gère un catalogue partagé ; « partager » est une action explicite distincte du CRUD.

## Architecture technique

Java 17, Spring Boot 3.5.16, Spring Cloud 2025.0.1, Gateway, Eureka, Config Server, OpenAPI et Resilience4j. Le Gateway utilise Spring Cloud LoadBalancer : choix aléatoire pour Forecast, équilibrage par défaut pour les autres services. Les échanges asynchrones utilisent RabbitMQ, des outbox et des confirmations de publication ; la livraison est au moins une fois, avec identifiants stables et reprises.

Le frontend React est compilé et servi par le Gateway. Keycloak fournit l’inscription et l’authentification OIDC avec Authorization Code / PKCE ; le Gateway et les services valident les JWT. Le worker d’embeddings FastAPI / ONNX produit des vecteurs multilingues MiniLM de 384 dimensions pour Qdrant.

Docker Compose définit **25 conteneurs** : 12 instances métier (deux par service), six bases métier, PostgreSQL Keycloak, Gateway, Eureka, Config Server, RabbitMQ et le worker d’embeddings. Les deux instances d’un service partagent sa propre base. Ce déploiement reste sur un seul hôte, sans réplication des bases. Alert est absent.

## Démarrer

Prérequis : Docker avec Compose v2, Python 3 et une connexion Internet pour les images, dépendances, modèles et fournisseurs météo. Pour développer hors Docker : Java 17, Maven et Node.js 22.

1. Copier `.env.example` vers `.env` et renseigner toutes les valeurs avec des secrets distincts. Des valeurs hexadécimales conviennent aux mots de passe utilisés dans les URI. Ne jamais versionner `.env`.
2. Construire et démarrer depuis la racine :

```shell
docker compose config --quiet
docker compose up -d --build
docker compose ps
```

Le premier démarrage peut prendre plusieurs minutes. Les six services métier sont configurés avec deux répliques. Le fichier `compose.local-build.yaml` sert uniquement à un assemblage local à partir de JAR et modèles déjà préparés ; un clone neuf doit utiliser `compose.yaml` et le Dockerfile source.

3. Synchroniser les paramètres Keycloak et importer les données réelles :

```shell
python scripts/provision-keycloak.py
python scripts/import-tunisia-weather.py
```

Le realm est importé au premier démarrage de la base Keycloak. Le script de provisionnement synchronise aussi un realm déjà existant. Aucun compte ou mot de passe personnel n’est publié. Utiliser « Créer un compte » dans l’accueil pour créer un utilisateur étudiant. La création du compte Keycloak et celle des préférences `/me` sont deux opérations distinctes.

| Interface | Adresse |
|---|---|
| Application | [localhost:8180](http://localhost:8180/) |
| Documentation API | [Swagger unifié](http://localhost:8180/swagger-ui/index.html) |
| Registre des instances | [Eureka](http://localhost:8762/) |
| Identité | [Keycloak](http://localhost:8088/) |
| Files et échanges | [RabbitMQ](http://localhost:15672/) |

Arrêter en conservant les données : `docker compose down`. L’option `-v` supprime les volumes et doit être réservée à une remise à zéro volontaire.

## Utilisation et données

L’accueil public affiche les boutons de connexion et de création de compte, sans menu latéral ni sélecteur de région. Après connexion, le sélecteur présente les 24 gouvernorats et les pages de consultation deviennent accessibles. « Qualité des données » correspond à DataHub.

Open-Meteo fournit les observations et prévisions de modèles météo ainsi que les données d’air CAMS, aux coordonnées du chef-lieu de chaque gouvernorat. Ces valeurs ne sont pas des moyennes du territoire ni nécessairement des mesures de stations. Les sources et dates restent visibles. Le bouton d’actualisation de l’interface relit les bases ; seule la commande d’import relance la collecte externe. Une installation neuve doit exécuter l’import pour remplir ses bases.

Les recommandations combinent la similarité sémantique et les seuils météo / AQI. Une donnée manquante rend le résultat incomplet. Les résultats ne constituent pas une garantie de sécurité.

Attribution : [Open-Meteo](https://open-meteo.com/), [CAMS](https://atmosphere.copernicus.eu/) et [GeoNames](https://www.geonames.org/), selon les conditions décrites dans le guide des données.

## Vérifier

```shell
mvn -B -ntp verify
npm --prefix Frontend ci
npm --prefix Frontend run build
python -m unittest discover -s scripts/tests
```

Avec la pile Docker disponible et `.env` renseigné, exécuter `python scripts/test-compose.py --forecast-replicas 2` dans un environnement de recette. Les scripts créent et nettoient leurs ressources de test ; éviter un profil de démonstration déjà utilisé pour cette recette. La CI vérifie aussi les échanges et l’arrêt / retour de Forecast. Les rapports du dossier Evidence précisent la date et le périmètre des vérifications locales ; ils ne garantissent pas l’état d’une autre installation.

## Organisation du dépôt

```text
Backend/          Six services métier, Gateway, Eureka, Config et bibliothèque commune
Frontend/         Application React et référentiel des gouvernorats
Infrastructure/   Worker d’embeddings et configuration ClickHouse
Documentation/    Diagrammes finaux, contrats, guides et relevés de vérification
scripts/          Provisionnement, import, recette et paquets de contribution
compose.yaml      Déploiement complet à partir des sources
.env.example      Noms des secrets à renseigner localement
```

Pour contribuer : récupérer `main`, créer une branche de travail, modifier le dossier concerné, lancer les vérifications pertinentes, puis ouvrir une demande d’intégration. Ne pas ajouter de secrets, données locales, volumes ni binaires de compilation au dépôt.
