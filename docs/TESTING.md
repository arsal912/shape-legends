# Testing

## Suites

| Command | What it covers | Time |
|---|---|---|
| `./gradlew :game:test` | JVM tests for everything in `:game` (below) | ~1 min |
| `./gradlew :app:testDebugUnitTest` | Robolectric tests for persistence and the clock guard | ~30 s |
| `./gradlew :app:lintDebug` | Android lint (0 errors required; warnings listed in the report) | ~6 min |
| `./gradlew :game:economySim --args="2000 25"` | Economy simulator CLI (see ECONOMY.md) | ~11 s |

### `:game` tests

| Class | Checks |
|---|---|
| `GenomeParityTest` | Kotlin genomes equal the design's JavaScript output for the golden seeds (`node tools/procgen_golden.mjs` regenerates them). |
| `PropertyTest` | 10,000 genome seeds valid, deterministic, blocklist-clean; 10,000 stages plus 1, 10⁶, 10⁹, `Long.MAX_VALUE / 2`; 10,000 rival names; PRNG stability. |
| `EngineTest` | Same seed gives the same state hash; scripted inputs are deterministic; headless speed over 1,000× (measured ~12,000×); every modifier ends; time limit; training never ends and resets; stronger teams win; stages at extreme indices keep finite numbers. |
| `ModesTest` | Tower floors, arena ranks, Elo, tickets, rank rewards and quits, challenges (daily, weekly gauntlet, trial best time), boost items. |
| `SeasonTest` | Season and pass validity at large indices, pass and bonus claims, weekly missions, rollover after a long absence (only the played season is rewarded, idempotent), rival board. |
| `TimeTest` | Local midnight and Monday week keys, DST day lengths, time zone changes never double a daily reward, long absences. |
| `EconomySimTest` | 400 stages: at most 5% walls, power never below 0.7× target, no negative wallets. |

### `:app` unit tests (Robolectric, SDK 35)

| Class | Checks |
|---|---|
| `PersistenceTest` | Atomic writes and checksum damage detection; crash leftovers; exactly-once claims across a restart; snapshot recovery; export/import keeps data and rejects tampering. |
| `ClockGuardTest` | Backward jumps, huge forward jumps and "before the last trusted time" pause rewards; normal time and time zone changes do not. |

Robolectric runs SDK 35 because its SDK 36 runtime needs Java 21 and the build uses JDK 17
(`app/src/test/resources/robolectric.properties`).

## Monkey

```bash
adb shell monkey -p com.zunogen.shapelegends.debug --throttle 30 --pct-syskeys 0 --pct-anyevent 0 --pct-flip 0 --pct-nav 0 --pct-majornav 0 --pct-appswitch 0 --pct-trackball 0 --pct-rotation 0 --pct-touch 65 --pct-motion 30 --pct-pinchzoom 5 -s 20270103 -v 30000
```

System keys are off because they open Android's screenshot tool, which itself stopped
responding on the emulator. Results are in [QA_CHECKLIST.md](QA_CHECKLIST.md).

## Not built yet

These are required by the brief and are **not** in the repository yet (see PROGRESS.md):
- Compose UI tests: the "no dead buttons" test, Back navigation and end-to-end flows.
- Roborazzi screenshot tests.
- Macrobenchmark and a Baseline Profile.
- LeakCanary checks.
- detekt.
