# MétéoSentinel — forecast-service

Responsable : **Dhia Borzli**. Base : **MongoDB**. Java 17, Spring Boot 3.5.16, Spring Cloud 2025.0.1. Port interne : 8212.

## Contenu livré

- `Backend/forecast-service/` : code et tests de ce service uniquement.
- `Backend/service-integration/` : bibliothèque commune nécessaire pour les événements, les appels REST et les rôles JWT. Ce n’est pas un autre microservice. La même copie est fournie dans les quatre paquets.
- `pom.xml` : parent réduit pour construire ce paquet extrait. **Ne pas remplacer le pom.xml global de l’équipe par ce fichier.**
- `Dockerfile`, `compose.yaml`, `.env.example`, scripts, collection Postman et exemple de données fictives.

## Fonctionnalités et configuration

- CRUD persistant : POST/GET sur `/api/forecasts/{city}/runs`, GET/PUT/DELETE sur cette route suivie de `/{id}`.
- Eureka : nom `forecast-service`, adresse IP découverte, identifiant d’instance unique ; Compose demande deux instances. Ne pas fixer le même instance-id pour deux processus.
- Appel synchrone sortant : GET /api/forecasts/{city}/observed → Weather, observation courante. Le jeton est transmis ; Spring Cloud LoadBalancer utilise Eureka ; Resilience4j entoure les appels.
- Producteur RabbitMQ : ForecastUpdated et ForecastDeleted : événements immuables dans le document MongoDB, publication différée et confirmations du broker.
- Consommateur RabbitMQ : WeatherUpdated : collection source_context ; EventArchived : accusé DataHub journalisé.
- Exchange durable `meteo.events`, confirmations de publication, files durables et quarantaine. La livraison est au moins une fois ; ne pas supposer une livraison exactement une fois.
- Keycloak : profil `secure`, validation JWT/JWKS, issuer, expiration et audience `meteosentinel-api`. Les écritures exigent le rôle `admin`. Le rôle doit être présent dans `realm_access.roles` dans le jeton du realm partagé.
- OpenAPI : `/v3/api-docs` dans le service, `/openapi/forecast` par le Gateway commun. Actuator : `/actuator/health`, `/actuator/info`.
- Base dédiée, initialisation du schéma au démarrage selon le service, volume Docker persistant. Aucun mot de passe réel, token, fichier `.env`, cache IDE ou dossier `target` n’est inclus.

## Construire avant le push

Extraire le ZIP, ouvrir ce dossier dans IntelliJ comme projet Maven, puis exécuter `mvn -B verify` à sa racine (Java 17 et Maven requis). Le Dockerfile reconstruit l’application depuis les sources ; il n’utilise pas de JAR privé préinstallé.

## Intégrer au dépôt de l’équipe

1. Partir d’un clone à jour du dépôt public et conserver ses propres changements dans un commit ou un stash.
2. Exécuter `powershell -File scripts/apply-to-team.ps1 -RepositoryPath D:\chemin\MeteoSentinel-AWD` depuis le paquet. Le script copie uniquement ce service, ajoute sa documentation et garde une sauvegarde locale des fichiers remplacés.
3. La bibliothèque commune doit être intégrée une seule fois. Si le script indique qu’elle diffère ou manque, coordonner ce changement ; l’option `-InstallSharedSupport` copie la bibliothèque et ajoute son module Maven sans supprimer les autres modules. Ne pas réimporter quatre versions concurrentes de cette bibliothèque.
4. Dans le dépôt de l’équipe : `mvn -pl Backend/forecast-service -am verify`, puis `git diff`.
5. Ajouter seulement `Backend/forecast-service` et `Documentation/Member-Packages/forecast-service.md`. Pour la première intégration commune seulement, ajouter aussi `Backend/service-integration` et le changement du `pom.xml` global. Faire un commit explicite, puis pousser sur la branche convenue par l’équipe. Ce paquet et le script n’effectuent aucun push.

Le script préserve les autres dossiers métier, le Frontend, Eureka et Gateway. Il n’efface pas les fichiers supplémentaires déjà présents dans le service ; examiner les éventuels fichiers obsolètes dans le diff.

## Lancer la partie personnelle avec l’infrastructure commune

Ce paquet n’est pas la plateforme complète : Eureka, Config Server, RabbitMQ, Keycloak et Gateway doivent déjà tourner sur le réseau Docker de l’équipe. Les autres services appelés doivent être présents pour les appels synchrones. Le réseau par défaut est `meteosentinel-complete_backend` ; adapter `TEAM_NETWORK` si nécessaire.

Copier `.env.example` vers `.env`, choisir les mots de passe de cette base et renseigner le mot de passe du RabbitMQ partagé. Ne pas pousser `.env`. Sur le poste de l’intégrateur, arrêter d’abord les instances `forecast-service` du Compose global avant de lancer ce remplacement pour éviter quatre instances et le mélange de deux bases. Les données de la base du paquet sont distinctes des données de la plateforme.

Puis : `docker compose up -d --build`, `docker compose ps`. Vérifier dans Eureka deux nouvelles instances UP de `forecast-service` et appeler l’API via le Gateway. `docker compose down` arrête ce paquet ; ne pas ajouter `-v` pour conserver ses données. Ne pas créer une seconde copie d’Eureka ou Keycloak.

## Données de démonstration et recette

Importer `Documentation/postman.collection.json`, fournir un token admin du realm partagé dans la variable locale `token`, puis exécuter la collection dans l’ordre. Le POST mémorise automatiquement `id` ; la suppression ne vise que cet ID. Les exemples portent la mention démonstration et ne représentent pas la météo réelle. Rafraîchir leurs dates avant un essai de recommandations. Ne pas exporter de token avec la collection.

## État de vérification

Les sources du projet ont été compilées ensemble. Le CRUD create/read/list/update de ce service a réussi sur sa vraie base pendant la recette d’intégration précédente. Une recette complète des appels entre services, des redémarrages et de l’interface reste en cours : des réponses 503 intermittentes du Gateway ont été observées. Les configurations ci-dessus sont présentes ; ce document ne certifie pas que tous les échanges de bout en bout sont validés. Voir `Documentation/build-verification.json` pour le résultat de la vérification indépendante de ce paquet lorsqu’il est disponible.
