# MétéoSentinel

Six microservices Spring Boot exposent des API métier derrière la passerelle. Chaque service possède sa base, appelle au moins un autre service en HTTP et publie et reçoit des messages RabbitMQ.

| Service | Base en Docker | Ressource CRUD |
|---|---|---|
| Weather | PostgreSQL | `/api/weather/{city}/history` |
| Forecast | MongoDB | `/api/forecasts/{city}/runs` |
| Air Quality | MySQL | `/api/air-quality/{city}/history` |
| User | MariaDB | `/api/users/me` |
| Activity | Qdrant | `/api/activities` |
| DataHub | ClickHouse | `/api/datahub/quality` |

Pour les collections, `POST` crée une ressource et renvoie son URL dans `Location`. `GET` lit la collection. `GET`, `PUT` et `DELETE` agissent sur `/{id}`. Pour User, les quatre opérations utilisent directement `/me` et le sujet du JWT identifie le profil.

## Démarrer dans Docker

Depuis le dossier qui contient `compose.yaml`, copier `.env.example` vers `.env`. Renseigner chaque ligne avec un secret distinct. Utiliser des valeurs hexadécimales pour les mots de passe intégrés aux URI. Docker importe le realm Keycloak au premier démarrage de sa base.

```shell
docker compose config --quiet
docker compose up -d --build --scale forecast-service=2
docker compose ps
```

Le portail et Swagger sont sur [la passerelle](http://localhost:8180/swagger-ui/index.html), le registre est sur [Eureka](http://localhost:8762), l’identité sur [Keycloak](http://localhost:8088) et les files sur [RabbitMQ](http://localhost:15672). Les répliques ont des identifiants Eureka distincts et partagent uniquement la base de leur service. Pour arrêter la pile et conserver ses données, utiliser `docker compose down`.

## Tester

1. Dans IntelliJ, ouvrir le `pom.xml` à la racine du dépôt avec Java 17. Exécuter `mvn test` pour les tests Spring.
2. Avec Docker démarré, ouvrir `http://localhost:8180/api/forecasts/design` plusieurs fois. Le champ `instanceId` permet de voir les deux instances Forecast.
3. Pour une requête protégée, demander un jeton au client confidentiel de test. Avec PowerShell, récupérer le secret depuis le fichier local et créer une variable d’environnement pour la recette.

```powershell
$env:METEO_CLIENT_SECRET = ((Get-Content .env | Where-Object { $_ -like 'METEO_CLIENT_SECRET=*' }) -split '=',2)[1]
$oidc = Invoke-RestMethod -Method Post -Uri 'http://localhost:8088/realms/meteosentinel/protocol/openid-connect/token' -Body @{
    grant_type = 'client_credentials'
    client_id = 'meteosentinel-cli'
    client_secret = $env:METEO_CLIENT_SECRET
    scope = 'activity.write'
}
$headers = @{ Authorization = "Bearer $($oidc.access_token)" }
Invoke-RestMethod -Headers $headers -Uri 'http://localhost:8180/api/datahub/events'
python scripts/test-compose.py --forecast-replicas 2
```

La recette crée ses données, vérifie les lectures, les mises à jour, les appels entre services et l’archivage, puis supprime ses ressources. L’exécuter dans une pile de test avec un profil `/me` encore disponible pour le client de test. Les journaux de réception affichent `DataHub archived event` avec l’identifiant de corrélation. Pour tester le circuit breaker, arrêter Forecast, lire `/api/forecasts/design` jusqu’au HTTP 503, puis redémarrer Forecast et vérifier le retour au HTTP 200. La CI automatise cette séquence.

Les paramètres du realm sont dans [realm.json](Backend/keycloak/realm.json). Si la base Keycloak contient déjà le realm d’un atelier précédent, reporter le client `meteosentinel-cli`, le scope optionnel `activity.write` et le mapper d’audience dans ce realm ou utiliser un nouveau projet Compose pour la recette. Le client Web utilise Authorization Code avec PKCE.

[Contrats des échanges](Documentation/Interactions.md) · [Atelier Gateway](Documentation/API-Gateway-Workshop.md) · [Atelier Activity](Documentation/Activity-Discovery-Observability.md). Les présentations, dossiers PDF et relevés de validation S4 conservés dans `Documentation` décrivent la remise historique.
