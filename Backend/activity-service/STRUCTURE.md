# Structure du microservice Activity

Les contrôleurs traitent HTTP, les services portent les traitements et le repository isole l'accès à Qdrant. Les URL et les formats JSON existants sont conservés.

```text
tn.esprit.meteosentinel/
├── controller/
│   ├── ActivityController
│   ├── WeatherAssessmentController
│   └── ActivityPublicationController
├── service/
│   ├── ActivityService
│   ├── WeatherAssessmentService
│   ├── ActivityPublicationService
│   └── impl/
│       ├── ActivityServiceImpl
│       ├── WeatherAssessmentServiceImpl
│       └── ActivityPublicationServiceImpl
├── repository/
│   ├── ActivityRepository
│   └── impl/QdrantActivityRepository
├── model/          # Activity et modèles existants
├── dto/            # ActivityInput : saisie et validation
├── client/         # Contrats OpenFeign
├── config/         # Sécurité et configuration RabbitMQ
├── messaging/      # Stockage technique FileOutbox
├── exception/      # ActivityExceptionHandler
├── discovery/      # Démonstration Eureka existante
└── observability/  # Sonde Qdrant et corrélation HTTP
```

## Chemins d'exécution

- CRUD : `ActivityController → ActivityService → ActivityServiceImpl → ActivityRepository → QdrantActivityRepository → Qdrant`.
- Évaluation synchrone : `WeatherAssessmentController → WeatherAssessmentService → WeatherAssessmentServiceImpl → WeatherClient` ; le service charge aussi l'activité via le repository.
- Publication asynchrone : `ActivityPublicationController → ActivityPublicationService → ActivityPublicationServiceImpl → FileOutbox` ; le relais de `ActivityMessagingConfiguration` publie ensuite vers RabbitMQ.

Chaque service applicatif possède une interface et une classe `Impl`. `FileOutbox` est un composant technique de persistance. Les diagnostics Eureka et les contrats de conception existants sont conservés.

## Vérification

Depuis la racine du dépôt : `mvn -pl Backend/activity-service -am test`.

Cette restructuration concerne uniquement Activity. Elle ne constitue pas une validation de bout en bout des intégrations Weather et RabbitMQ.
