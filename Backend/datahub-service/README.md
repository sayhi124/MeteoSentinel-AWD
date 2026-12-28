# DataHub Service

Responsable : **Toute l’équipe**. Base exclusive prévue : `datahub_db`.

Historiser les événements et produire des rapports de qualité et d’évaluation.

Le service expose un CRUD REST pour `EventRecord` et `QualityReport`. Le profil local stocke ces ressources dans des maps concurrentes en mémoire : les données disparaissent au redémarrage. ClickHouse reste la base cible, mais aucun adaptateur de persistance ClickHouse n'est encore fourni.

Port local : 8217. GET `/actuator/health` et `/api/datahub/design`. Lancement depuis la racine avec `scripts/start.ps1`.

| Méthode | URL | Action |
|---|---|---|
| POST | `/api/datahub/events` | Créer un événement |
| GET | `/api/datahub/events` | Lister les événements |
| GET | `/api/datahub/events/{id}` | Lire un événement |
| PUT | `/api/datahub/events/{id}` | Modifier un événement |
| DELETE | `/api/datahub/events/{id}` | Supprimer un événement |
| POST | `/api/datahub/quality` | Créer un rapport de qualité |
| GET | `/api/datahub/quality` | Lister les rapports |
| GET | `/api/datahub/quality/{id}` | Lire un rapport |
| PUT | `/api/datahub/quality/{id}` | Modifier un rapport |
| DELETE | `/api/datahub/quality/{id}` | Supprimer un rapport |

Les requêtes de création peuvent omettre l’UUID ; le service en génère un. Le profil local est sans authentification et lié à `127.0.0.1`. Le profil `secure` active la validation JWT. `databaseConnected:false` reste exact : la persistance ClickHouse n’est pas implémentée. Le rapport d’erreurs de prévision est encore planifié et renvoie 501.
