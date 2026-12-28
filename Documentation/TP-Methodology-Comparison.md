# Comparaison avec les corrections des TP

Analyse des quatre fichiers fournis le 28 décembre 2026. Les exemples des supports sont utilisés pour comparer la méthodologie ; les commandes de publication qu’ils contiennent n’ont pas été exécutées automatiquement.

| Sujet | Correction du TP | MétéoSentinel | Conclusion |
|---|---|---|---|
| Docker Java | JAR Maven, image Java 17, copie du JAR, `java -jar` | Java 17 et JAR exécutable ; `Dockerfile.runtime` pour un JAR construit localement ; Dockerfile multi-stage pour construire depuis les sources | Même principe ; deux chemins de construction |
| Dockerfile | `ADD` et `EXPOSE` | `COPY`, utilisateur non root, image JRE Alpine ; ports déclarés dans Compose | Différences d’écriture, pas changement de technologie. EXPOSE est une indication, pas la publication du port |
| Compose | Services, `build`, environnement, réseau, dépendances, plusieurs instances | Même mécanisme, volumes persistants, contrôles de santé, deux répliques par service métier | Même méthodologie, configuration plus étendue |
| Adresses internes | Nom du service Eureka à la place de localhost dans un conteneur | `http://eureka-server:8762/eureka/` et noms des bases/broker sur le réseau Compose | Même mécanisme ; le port 8762 diffère du 8761 illustratif |
| Gateway | Spring Cloud Gateway WebFlux, routes Java vers `lb://...`, découverte Eureka | Même Gateway et `lb://...`, routes dans `application.yml` | Équivalent ; YAML au lieu d’un RouteLocator Java |
| JWT | OAuth2 Resource Server validant un issuer Keycloak | Même validation, avec audience et rôles, y compris dans les services métier | Même principe, autorisations plus détaillées |
| CORS | Front Angular sur :4200, filtre CORS | React servi depuis le Gateway :8180 ; proxy Vite en développement | Même origine en usage normal : pas besoin de copier l’origine Angular du TP |
| RabbitMQ | Spring AMQP, RabbitTemplate, file durable, `@RabbitListener` | Spring AMQP, RabbitTemplate, files durables et `@RabbitListener` | Même bibliothèque et même modèle producteur/consommateur |
| Routage RabbitMQ | Envoi d’une chaîne vers `jobQueue` via l’exchange par défaut | Messages JSON versionnés, exchange topic `meteo.events`, bindings par clé | Différence de topologie ; ce n’est pas un autre système de messagerie |
| Déclenchement | Le service Job sauvegarde puis publie à la création | Weather/Air Quality/User : outbox SQL transactionnelle ; Forecast : événements en attente dans MongoDB ; Activity : publication explicite | La notification conserve le même objectif ; livraison découplée pour résister aux pannes |
| Traitement reçu | Le consommateur affiche le message dans la console | Archivage ClickHouse, contexte persistant, recalcul des évaluations ; accusés journalisés | Traitement métier ajouté au mécanisme du TP |
| Persistance métier | Entités et repositories JPA/MySQL, DTO et mapper, service transactionnel | Activity : contrôleur, interface service, implémentation et repository ; Weather/Air Quality : store SQL commun ; Forecast : MongoRepository/MongoTemplate ; DataHub : store SQL ClickHouse | Les couches et technologies de persistance ne sont pas une copie du TP. Elles sont adaptées aux bases distinctes ; les opérations REST et la validation conservent leur rôle |
| Images distantes | Tag et push Docker Hub, pull et essai KillerCoda | Images construites et exécutées localement ; aucune preuve de publication Docker Hub ou de test KillerCoda | Partie non réalisée : ne pas annoncer une conformité complète à cette étape |

## Limites de la vérification

La présence d’une configuration ne certifie pas son fonctionnement de bout en bout. Les builds et tests des paquets membres ont réussi, mais des 503 intermittents ont été observés lors de la recette précédente des appels entre services. Les changements de données et d’interface doivent être vérifiés dans la nouvelle recette. Rien n’a été publié vers GitHub ou Docker Hub dans cette analyse.

## Supports analysés

- `D:/Downloads/Dotttcument.pdf` : séance 9, Docker Compose, cinq pages.
- `D:/Downloads/Atelier - Dockerisation d'un MS.pdf` : quinze pages, JAR, image locale, Docker Hub et KillerCoda.
- `D:/Downloads/apiGateway.zip` : RouteLocator Java, validation JWT et CORS pour Angular.
- `D:/Downloads/Correction workshop rabbitMQ.zip` : JobProducer, RabbitMQConfig, JobConsumer et JobService.

## Source de données retenue

[Open-Meteo Weather API](https://open-meteo.com/en/docs) et [Air Quality API](https://open-meteo.com/en/docs/air-quality-api). Ces données proviennent de modèles météorologiques et CAMS : ce sont des données réelles d’un fournisseur, mais pas nécessairement des mesures de station. Chaque gouvernorat est représenté par les coordonnées de son chef-lieu, pas une moyenne de tout son territoire. Attribution [Open-Meteo](https://open-meteo.com/) / [CAMS](https://atmosphere.copernicus.eu/) et [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
