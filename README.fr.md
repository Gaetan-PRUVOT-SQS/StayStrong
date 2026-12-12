# Stay Strong

[English](README.md) · Français

App Android **hors ligne** : circuit au poids de corps, niveaux, agenda.

[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)

## Présentation

Application Android **hors ligne** pour un circuit au poids de corps :

**Tractions → Pompes → Squats → Killy → Gainage**

Programmes par niveaux, chrono de repos, saisie des séries max, séance complète, agenda avec historique, articles, export/import.

<p align="center">
  <img src="assets/gifs/demo-parcours.gif" alt="Parcours de l'application Stay Strong" width="280"/>
</p>

<p align="center">
  <em>Aperçu : démarrage → entraînement → niveaux → séance → agenda → articles</em>
</p>

## Fonctionnalités

- Circuit fixe au poids de corps
- Niveaux de progression
- Chrono de repos
- Suivi des séries / max
- Agenda et historique
- Articles
- Export / import des données
- Fonctionnement 100 % hors ligne

## Stack

- Kotlin
- Jetpack Compose
- Android (hors ligne d'abord)

## Restaurer une sauvegarde

Les exports Stay Strong v2 et v3 peuvent être importés. Un export valide remplace la progression et l’historique ; les préférences comme le mode sombre ne changent pas. Fais un export de ta progression actuelle avant un remplacement.

## Build

```bash
cd StayStrongApp
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

## Licence

[Apache License 2.0](LICENSE)
