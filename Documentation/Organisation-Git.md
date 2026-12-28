# Organisation Git et intégration

Le dépôt public [MétéoSentinel-AWD](https://github.com/sayhi124/MeteoSentinel-AWD) conserve la version intégrée sur `main`. Chaque membre récupère cette branche avant de créer sa branche de contribution. Les branches personnelles déjà présentes ne sont ni supprimées ni réécrites par la publication finale.

Pour une évolution, créer une branche, modifier le périmètre concerné, exécuter les vérifications puis proposer une pull request. Les contrats HTTP et RabbitMQ partagés sont décrits dans [Interactions.md](Interactions.md). La bibliothèque `Backend/service-integration` porte les mécanismes communs ; elle n’est pas un microservice déployé.

GitHub Issues sert au suivi des tâches et des anomalies. [TASKS.md](../TASKS.md) présente les livrables de la version intégrée, sans prétendre refléter l’état courant des tickets distants. La CI du dépôt exécute Maven, le build React et une recette Docker ; son résultat doit être consulté pour chaque commit.

## Livrables de la version finale

Six services métier avec leurs bases, échanges synchrones et asynchrones, infrastructure de découverte et de sécurité, frontend et collecte réelle pour les 24 gouvernorats. Les [diagrammes finaux](Diagrams/Validation-Architecture/README.md) correspondent à cette implémentation. Les présentations et plans S4 conservés dans le dépôt sont historiques.

## Points de vigilance

L’environnement local possède plusieurs moteurs de bases et demande de la mémoire. La collecte dépend des fournisseurs externes et de leurs limites ; les données sont datées et les absences restent visibles. Les événements sont livrés au moins une fois : les consommateurs doivent conserver leurs mécanismes d’idempotence. Les résultats de recommandation ne garantissent pas la sécurité d’une sortie.

Les mots de passe, jetons, comptes de test locaux et volumes restent hors Git. Les valeurs de `.env.example` sont vides et doivent être renseignées sur chaque poste.
