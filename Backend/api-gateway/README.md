# api-gateway

Infrastructure partagée, port 8180. Projet Spring Boot autonome. Voir la racine pour le lancement. Aucun service métier ni base métier partagée.

Version intégrée : les sept routes utilisent les noms logiques Eureka sur le registre commun `8762`. La documentation Swagger est disponible localement sur `/swagger-ui/index.html`, avec Activity (`/openapi/activity`) et Forecast (`/openapi/forecast`). DataHub reste un squelette.

Le profil additionnel `random` active la stratégie Random uniquement pour `forecast-service`. Les autres services gardent Round Robin. `LoadBalancerDiagnostics` journalise les classes sélectionnées. Le profil local `integration` désactive Config Server ; il ne remplace pas le profil `secure` pour un déploiement authentifié.

[Origine des contributions et tests de la version commune](../../Documentation/Team-Integration.md).
