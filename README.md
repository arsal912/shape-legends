# Shape Legends: Elemental Clash

An offline, landscape 2D fighting and collection game for Android by **Zunogen**
(`com.zunogen.shapelegends`). Every fighter ("Shape"), campaign stage, tower floor, arena rival,
challenge and season is generated from seeds, so content never runs out. No account, no ads, no
purchases, no internet permission.

## Requirements

- JDK 17, Android SDK with platform 36 (compileSdk/targetSdk 36, minSdk 26)
- The Gradle wrapper downloads Gradle 8.14.3 (checksum pinned)
- Optional, for the asset tools: Node 20+ and headless Chrome (icons, design parity), Python 3 with
  `numpy scipy soundfile fonttools` (audio, fonts)

Create `local.properties` with `sdk.dir=/path/to/Android/Sdk` if Android Studio has not done it.

## Build and run

```bash
./gradlew :app:assembleDebug
```

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The debug build installs next to a release build as `com.zunogen.shapelegends.debug`.
Release builds and signing are described in [docs/RELEASE.md](docs/RELEASE.md).

## Test

```bash
./gradlew :game:test :app:testDebugUnitTest :app:lintDebug
```

Details, including the economy simulator and the monkey run, are in [docs/TESTING.md](docs/TESTING.md).

## Project structure

| Path | What it is |
|---|---|
| `game/` | Pure Kotlin/JVM module: procgen (PRNG, Shapes, stages, tower, arena, challenges, seasons), the deterministic battle engine and AI, balance, save model and all game rules. No Android imports. |
| `app/` | Android app: Compose UI for every design screen, battle renderer (SurfaceView), audio, persistence, reminders. |
| `design/` | The Claude Design canvas export the app is built from, plus `tokens.json`. |
| `tools/` | Design audit, tokens → Kotlin, icon and font builders, JS parity fixtures, audio synthesis. |
| `docs/` | Architecture, design audit and deviations, procgen, economy, testing, performance, QA, release, progress. |
| `store/` | Play Store listing copy, privacy policy and the 512 px icon. |
| `third_party/` | Licences of bundled third-party assets (fonts). |

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for how the pieces fit together and
[docs/PROGRESS.md](docs/PROGRESS.md) for the current state, including what is not done yet.
