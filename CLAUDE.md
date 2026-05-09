# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

Fecchio Heighs is a native Android altimeter app written in Java. It displays real-time altitude from GPS, with a dark "Jarvis-style" UI theme (cyan-on-black). The app has two screens: an animated splash screen and the main altitude display.

## Build Commands

```bash
./gradlew assembleDebug          # Build debug APK
./gradlew assembleRelease        # Build release APK
./gradlew test                   # Run unit tests
./gradlew connectedAndroidTest   # Run instrumented tests (requires device/emulator)
./gradlew lint                   # Run Android lint
```

## Architecture

- **Single-module Gradle project** (`app/`) with Kotlin DSL build files and a version catalog (`gradle/libs.versions.toml`).
- **Language**: Java 11. No Kotlin, no Jetpack Compose — uses traditional XML layouts with `ConstraintLayout` and `CardView`.
- **Two activities**:
  - `SplashActivity` — animated boot sequence (scan line, fade-ins, status text progression), then navigates to `MainActivity`.
  - `MainActivity` — implements `LocationListener` and `SensorEventListener`. Altitude engine with GPS + barometer fusion, moving average filter, and geoid correction.
- **No dependency injection, no networking, no database** — purely local sensor-based app.
- **UI theme**: Material 3 NoActionBar base, dark background (`#0A0A0A` / `#000000`), cyan accent (`#00D9FF`). HUD grid (`HudGridView`), glow effects, corner brackets, scan line animations. Defined in `res/values/themes.xml` and `res/values/colors.xml`.
- **Strings are in Portuguese** (Brazilian). All user-facing text is in `res/values/strings.xml`.

## Altitude Engine

The altitude system in `MainActivity` uses a priority-based fusion of two sources:
1. **Barometer calibrated** (best: ~2m accuracy) — `TYPE_PRESSURE` sensor + ISA formula, calibrated with GPS offset
2. **GPS corrected** (~10-30m accuracy) — WGS84 altitude corrected to MSL via simplified geoid model
3. **Barometer uncalibrated** (fallback, ~50m error) — ISA formula without GPS calibration, works 100% offline

Key methods: `computeBestAltitude()` (fusion logic), `pressureToAltitude()` (ISA barometric formula), `estimateGeoidHeight()` (simplified geoid correction), `addToBufferAndAverage()` (5-sample moving average filter).

## Key Details

- **Min SDK 24, Target SDK 36, Compile SDK 36**
- **Permissions**: `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `INTERNET`, `ACCESS_NETWORK_STATE`
- **Hardware features** (optional): barometer (pressure sensor), GPS
- Location updates: 1-second interval, 0.5-meter minimum distance. GPS and Network providers listened simultaneously.
- Altitude display supports meters and feet (conversion factor `3.28084`), toggled via `useMeters` boolean in `MainActivity`
