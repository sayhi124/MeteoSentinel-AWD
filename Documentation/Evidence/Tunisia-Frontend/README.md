# Vérification de l’interface et des données tunisiennes

- Page publique sans menu latéral ni sélecteur ; boutons de connexion et d’inscription. Le sélecteur des 24 gouvernorats est disponible après connexion.
- Les 24 localisations affichent météo, air et prévisions provenant du fournisseur, avec attribution et dates.
- Inscription Keycloak réelle : rôle étudiant, sans rôle administrateur, identifiant de sujet présent ; le gouvernorat sélectionné est conservé au retour.
- Profil MariaDB et activité Qdrant : création, lecture, modification, suppression ; embeddings réels et publication Activity.
- Recommandations synchrones et évaluation à partir du contexte RabbitMQ.
- Neuf appels synchrones vérifiés depuis le navigateur ; six vues de contexte/archives reçus.
- CRUD administrateur vérifié pour Weather, Air Quality, Forecast et DataHub ; refus d’une écriture météo par un étudiant.
- Déconnexion : retour à la page publique sans menu latéral.
- 32 contrôles navigateur réussis ; aucune exception JavaScript non interceptée ; captures ordinateur et mobile.
- 25 conteneurs sains et deux instances UP par service métier au contrôle final.
- Les sept conteneurs de bases ont été redémarrés sans suppression de volumes. Après récupération, les données des 24 gouvernorats, le profil, le catalogue, les vecteurs et l’authentification sont conservés.
- Trois tests ETL couvrent les valeurs invalides, la précision temporelle MongoDB et une reprise déterministe ; une reprise des 24 versions en cache a été vérifiée sans POST ni PUT.

## Rapports

`browser-verification.json` : contrôles UI et relevés des 24 localisations. `final-verification.json` : lectures après les CRUD, état Eureka et conteneurs. `persistence-verification.json` : redémarrages et reprise après récupération. Le compte d’inscription et les ressources temporaires du parcours navigateur ont été supprimés.

Une lecture Air Quality a renvoyé 503 pendant la récupération des connexions et de la découverte après redémarrage des bases. Les lectures finales ont ensuite réussi ; ce rapport ne prétend pas qu’un redémarrage est sans interruption.

Les données sont des sorties de modèles aux coordonnées des chefs-lieux, pas une moyenne de chaque gouvernorat. La collecte reste une commande explicite ; actualiser la page relit les bases. Les rapports ci-dessous documentent la recette locale ; les images Docker restent construites depuis les sources.

Le dernier ajustement du sélecteur est vérifié séparément dans `welcome-selector-verification.json` : absent avant connexion, présent après connexion avec 24 choix. Les captures publiques ont été actualisées.
