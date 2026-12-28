# État de la version finale

| Périmètre | Référent | Livré dans la version intégrée |
|---|---|---|
| Weather | Nour Maroufi | CRUD PostgreSQL, contexte air, événements météo, deux instances |
| Forecast | Dhia Borzli | CRUD MongoDB, versions horaires, contexte observé, événements de prévision, deux instances |
| Air Quality | Kaouther Nalouti | CRUD MySQL, appels Forecast / DataHub, contexte reçu et événements air, deux instances |
| User | Ahmed Ben Mahmoud | CRUD du profil par sujet JWT, MariaDB, appel Activity et contexte des publications, deux instances |
| Activity | Mohamed Aziz Sayhi | CRUD Qdrant, embeddings, recommandations, appels synchrones, contexte RabbitMQ et partage, deux instances |
| DataHub | Toute l’équipe | CRUD ClickHouse, archives et reçus RabbitMQ, appel Activity, deux instances |
| Infrastructure | Toute l’équipe | Gateway, Eureka, Config Server, RabbitMQ, Keycloak, conteneurs et volumes |
| Frontend | Toute l’équipe | Connexion / inscription, 24 gouvernorats, CRUD, recommandations et vues des échanges |
| Documentation | Toute l’équipe | 24 diagrammes finaux, guides, contrats, relevés de recette et instructions de lancement |

Les preuves de recette datées sont dans [Documentation/Evidence/Tunisia-Frontend](Documentation/Evidence/Tunisia-Frontend/README.md). Une installation neuve doit renseigner ses secrets et exécuter l’import météo ; les volumes de données locaux ne sont pas publiés dans Git.

Suivi des évolutions : [GitHub Issues](https://github.com/sayhi124/MeteoSentinel-AWD/issues).
