# Stay Strong

English · [Français](README.fr.md)

**Offline** Android bodyweight training app: circuits, levels, agenda.

[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)

## Overview

**Offline** Android app for a bodyweight circuit:

**Pull-ups → Push-ups → Squats → Wall sit → Plank**

Level-based programs, rest timer, max sets logging, full session flow, agenda with history, articles, export/import.

<p align="center">
  <img src="assets/gifs/demo-parcours.gif" alt="Stay Strong app walkthrough" width="280"/>
</p>

<p align="center">
  <em>Preview: start → training → levels → session → agenda → articles</em>
</p>

## Features

- Fixed bodyweight circuit
- Progression levels
- Rest timer
- Sets / max tracking
- Agenda and history
- Articles
- Data export / import
- Fully offline

## Stack

- Kotlin
- Jetpack Compose
- Android (offline first)

## Restore a backup

Stay Strong v2 and v3 exports can be imported. A valid export replaces progress and session history, leaving preferences such as dark mode unchanged. Export your current progress before replacing it.

## Build

```bash
cd StayStrongApp
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

The application's JVM suite includes Compose journeys and Android storage checks through Robolectric. This does not replace on-device tests: with a connected device or emulator, run `./gradlew :app:connectedDebugAndroidTest`.

## Coverage

From `StayStrongApp`, run `./gradlew :app:checkDebugCoverage`. It runs the debug JVM suite, writes HTML and XML reports to `app/build/reports/jacoco/debugCoverageReport/`, and requires **90% on each** of four metrics: lines, branches, methods and instructions. The report uses the compiled app classes, including Compose screens, and does not count test classes.

Run `./gradlew :app:debugCoverageReport` to measure without enforcing the thresholds. JaCoCo does not measure independent conditions (MC/DC). This report does not include on-device instrumentation tests.

## License

[Apache License 2.0](LICENSE)
