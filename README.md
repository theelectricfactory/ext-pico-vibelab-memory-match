# Memory Match

## Overview

Memory Match is a mixed-reality memory game for PICO headsets. A wall of 3D cubes floats in front of the player; each cube hides an object, and the goal is to find every pair as fast as possible. It offers three difficulty levels (6, 10 and 18 pairs), personal best times, combo effects, music and sound effects, English and Simplified Chinese, and an optional gradient backdrop that can be switched on in Settings.

The first launch opens on a short How to play screen. During a round, Settings or Quit pause the clock until the player comes back. Quitting always asks for confirmation first. The language, the separate music and effects volumes, the backdrop and the best time for each level are saved on the device.

Memory Match is made to be published on **PICO VibeLab**.

## Tech Stack

### Platform

- PICO OS 6.
- Full-space app: the default container is a **Stage** in **Mixed** style (virtual content over the passthrough view of the room).
- 2D UI as attachment panels inside a `SpatialView`: the menu (with Settings, How to play and the quit confirmation), the in-round stats panel and the win panel. The title and the game board are 3D entities.

### Language and SDK

- Kotlin 2.0.0.
- Jetpack Compose, through the Compose implementation that ships with SpatialUI.
- PICO Spatial SDK, BOM `com.pico.spatial:bom:6.2.8`:
  - `com.pico.spatial.core:core`: ECS entities, meshes, materials, textures and tween animations for the 3D board, the effects and the backdrop.
  - `com.pico.spatial.ui:platform`: the Stage launch activity, Stage navigation and dp-to-meter conversion.
  - `com.pico.spatial.ui:foundation`: the app entry point, `SpatialView` with its attachment panels, 3D tap gestures, hover effect, controller haptics and depth offsets.
  - `com.pico.spatial.ui:design`: `PicoTheme`, text and icons for the panels.
- Spatial Editor: the 3D scene (the cube and the objects) is authored in the Spatial Editor project in `editor-asset/`. It is already packed into `app/src/main/assets/editor-asset.bundle`, so building the app does not need Spatial Editor.

### Build

| Tool | Version |
|---|---|
| Gradle | 8.13 (wrapper included) |
| Android Gradle Plugin | 8.13.2 |
| Java (source / target) | 11 |
| compileSdk / minSdk / targetSdk | 35 / 35 / 35 |
| ABI | `arm64-v8a` |

### Content creation tools

ElevenLabs, Tripo AI, Figma Make, Weavy, Blender, OpenAI.

### AI Model

Claude Opus 5.5 (Anthropic).

## Requirements and Setup

- JDK 17 or newer, required to run the Android Gradle Plugin 8.x (the code itself targets Java 11).
- Android SDK with API level 35.
- A PICO headset running PICO OS 6, or the PICO emulator.
- Recommended: the PICO CLI (`npm install -g @picoxr/pico-cli`), to run the PICO emulator and install the app on a headset or emulator.

The PICO Spatial SDK libraries are downloaded by Gradle from public Maven repositories. Create a `local.properties` file in the project root with the path of your Android SDK:

```properties
sdk.dir=/path/to/Android/sdk
```

On macOS this is usually `~/Library/Android/sdk`.

The app asks for no Android permissions.

## Build

For testing, build a debug APK:

```bash
./gradlew :app:assembleDebug
```

It is written to `app/build/outputs/apk/debug/app-debug.apk`, signed with the Android debug key, ready to install on a headset or the emulator.

For publishing, build a release APK:

```bash
./gradlew assembleRelease
```

It is written to `app/build/outputs/apk/release/app-release-unsigned.apk`. The project has no release signing configuration: PICO signs the APK when it publishes the app.

## Project Structure

```
app/                     The application module
  src/main/java/.../game/      Game rules (pure Kotlin): difficulty, deck, state machine, best times
  src/main/java/.../content/   The Stage content: board, wall, panels, effects, motion, sound, settings
  src/main/java/.../platform/  Application and launch activity
  src/main/java/.../theme/     PicoTheme wrapper and fonts
  src/main/res/                Strings (English and Chinese), fonts, icons, logo, sounds and music
  src/main/assets/             The packed 3D scene (editor-asset.bundle)
editor-asset/            Spatial Editor project with the 3D scene (not part of the Gradle build)
licenses/                Licenses of the fonts the app uses
```
