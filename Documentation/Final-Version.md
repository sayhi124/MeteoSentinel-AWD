# Version finale intégrée

Cette livraison rassemble le code des six services métier, l’infrastructure, le frontend, la collecte réelle pour les 24 gouvernorats et les diagrammes de validation.

## Vérifications du 28 décembre 2026

| Vérification | Résultat |
|---|---|
| Maven `verify` sur tous les modules | Réussi : 43 tests, 0 échec, 0 erreur, 0 ignoré |
| Build React / Vite | Réussi |
| Tests de l’import météo | 3 tests réussis |
| Validation de la configuration Docker Compose | Réussie |
| État du déploiement local | 25 conteneurs démarrés et sains |
| Registre Eureka | 2 instances UP pour chacun des 6 services métier |
| Dossier de diagrammes | 24 sources UML, 24 SVG, 24 PNG, PDF complet de 24 pages et 6 PDF par périmètre |
| Contrôle des fichiers à publier | Secrets locaux et fichiers d’exécution exclus |

Ces résultats décrivent la recette locale au moment de la livraison. Les rapports détaillés des parcours navigateur et de persistance sont conservés dans [Evidence/Tunisia-Frontend](Evidence/Tunisia-Frontend/README.md). La CI distante produit son propre résultat après publication ; un build local réussi ne préjuge pas de son résultat.

## Accès aux livrables

- [Instructions et architecture](../README.md)
- [Diagrammes finaux](Diagrams/Validation-Architecture/README.md)
- [Dossier PDF complet](Diagrams/Validation-Architecture/MeteoSentinel-Diagrammes-Complets.pdf)
- [Contrats synchrones et asynchrones](Interactions.md)
- [Sources et import des données](Tunisia-Weather-Guide.md)

Une installation neuve construit les images depuis les sources, renseigne ses propres secrets et exécute le provisionnement Keycloak puis l’import météo. Les volumes des bases locales et les comptes de démonstration privés ne sont pas inclus dans Git. Le service Alert reste absent.
