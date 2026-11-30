# Atelier API Gateway avec Forecast

## Partie 1 — Création du module

La Gateway est un module Maven dans le même projet IntelliJ que Forecast. Elle écoute sur `8085`. Pour les tests dynamiques, démarrer Eureka sur `8761`, MongoDB sur `27017` et Forecast sur `8086` et `8087`. La seconde instance Forecast utilise l’option IntelliJ `-Dserver.port=8087`.

## Partie 2 — Routage statique

Depuis la racine du projet, lancer la Gateway en mode statique. La destination est `http://localhost:8086`.

```powershell
.\mvnw.cmd -f api-gateway/pom.xml spring-boot:run "-Dspring-boot.run.profiles=static"
```

## Partie 3 — Routage dynamique avec Eureka

Arrêter la Gateway statique, puis la relancer sans profil pour découvrir les instances via `lb://service-forecast`.

```powershell
.\mvnw.cmd -f api-gateway/pom.xml spring-boot:run
```

Par défaut, [les logs Round Robin](captures/round-robin.log) montrent que les requêtes alternent entre `8086` et `8087`. Le profil `random` active `RandomLoadBalancer` uniquement pour Forecast. [Les logs Random](captures/random.log) montrent les ports choisis pour les requêtes.

```powershell
.\mvnw.cmd -f api-gateway/pom.xml spring-boot:run "-Dspring-boot.run.profiles=random"
```

## Partie 4 — Swagger et Postman

Le [portail Swagger](http://localhost:8085/swagger-ui.html) expose la documentation des deux routes Forecast via la Gateway. [Capture du portail](captures/swagger-forecast.png)

La [collection Postman](Atelier_API_Gateway.postman_collection.json) est disponible dans le workspace `dhia_web`. Elle teste la prévision courante de Tunis et les historiques de Tunis et de Sfax. La prévision courante renvoie un `ForecastRun` qui contient les `ForecastHour`. Le test utilise une prévision de démonstration à Tunis. Pour charger une prévision sur une base vide, voir l’étape MongoDB du [README Forecast](../README.md).

Le Collection Runner a validé les trois réponses HTTP `200` via la Gateway.
