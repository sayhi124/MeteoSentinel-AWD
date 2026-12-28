# Diagrammes de validation — MétéoSentinel

Ce dossier contient les **24 diagrammes révisés** du projet intégré : une vue générale et quatre vues pour chacun des services Forecast, Activity, Air Quality, DataHub et Weather.

[Galerie des 24 images](index.html) · [Dossier PDF complet](MeteoSentinel-Diagrammes-Complets.pdf)

| Périmètre | PDF | Responsable |
|---|---|---|
| Général | [4 diagrammes](00-General/MeteoSentinel-General-Diagrammes.pdf) | Toute l’équipe |
| Forecast | [4 diagrammes](01-Forecast/MeteoSentinel-Forecast-Diagrammes.pdf) | Dhia Borzli |
| Activity | [4 diagrammes](02-Activity/MeteoSentinel-Activity-Diagrammes.pdf) | Mohamed Aziz Sayhi |
| Air Quality | [4 diagrammes](03-Air-Quality/MeteoSentinel-Air-Quality-Diagrammes.pdf) | Kaouther Nalouti |
| DataHub | [4 diagrammes](04-DataHub/MeteoSentinel-DataHub-Diagrammes.pdf) | Toute l’équipe |
| Weather | [4 diagrammes](05-Weather/MeteoSentinel-Weather-Diagrammes.pdf) | Nour Maroufi |

Chaque dossier contient les mêmes quatre images PNG : `01-architecture-physique`, `02-architecture-logique`, `03-cas-utilisation` et `04-classes-analyse`. Les PDF sont assemblés à partir de ces images. Les anciennes sources PlantUML et leurs SVG ne sont plus publiés ici, car ils ne représentent pas exactement cette révision. L’historique Git les conserve.

Les acteurs principaux des cas d’utilisation sont Visiteur, Utilisateur et Administrateur, selon les fonctions de chaque service. Les services externes sont des acteurs secondaires. Les diagrammes de classes sont des modèles d’analyse : leurs concepts ne sont pas tous des entités Java ni des tables, et les références entre services ne sont pas des clés étrangères entre bases.

Le déploiement local utilise HTTP sur le port 8180. Les vues physiques décrivent deux instances pour chacun des six services métier sur un hôte Docker, avec une base propre à chaque service. Le collecteur Python est lancé hors des conteneurs.
