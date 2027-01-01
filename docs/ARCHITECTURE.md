# Architecture

## Modules

```
:app  (Android, Compose)                       :game  (pure Kotlin/JVM, no Android)
 ├─ ShapeLegendsApp / AppContainer  ───────────▶ balance   Balance (balance.json), EconomySim
 ├─ nav/        routes + NavHost                 procgen   Mulberry32, SplitMix64, Genome, NameGen
 ├─ feature/*   one file group per design area   content   Stages, Tower, Arena, Challenges, Seasons,
 ├─ battle/     SurfaceView loop, renderer,                modifiers, enemies, goals
 │              HUD, training overlay            engine    Battle (60 Hz), Fighter, AI, events
 ├─ ui/         theme tokens, components,        model     Element, classes, stats formulas, skills
 │              procedural fighter painter       save      SaveState + all rules (GameLogic, Results,
 ├─ data/       GameStore, AtomicJsonFile,                 ShapeOps, Meta, ModeLogic, SeasonLogic)
 │              Settings, SaveTransfer           util      Time (injected clock), number formats
 └─ audio/      SoundPool cues, music
```

`:game` has no Android dependency, so every rule, generator and the whole battle simulation run
in plain JVM tests and in the economy simulator.

## Decisions that differ from the original brief

| Brief | Built | Why |
|---|---|---|
| Hilt | Manual DI (`AppContainer`) | One small object graph; no annotation processing, faster builds, nothing to keep in R8. |
| Room | One JSON document (`SaveState`) written atomically | The whole save is a few hundred KB at most, always read and written together; a single atomic file makes every change a transaction with no schema migrations beyond `SaveMigrations`. |
| Separate procgen/engine/balance modules | One `:game` module with packages | Same isolation (no Android), less build configuration. |

## Data flow

```
UI event ─▶ app.store.update { s -> GameLogic.xxx(s, …) }     (pure function of the save)
               │  under a Mutex: apply, write atomically (tmp + fsync + rename + SHA-256),
               │  then publish to StateFlow
               ▼
          StateFlow<SaveState> ─▶ Compose screens recompose
```

- Rewards that must never be granted twice go through `store.claim(id) { … }`; the claim id is
  stored in the same save write as the reward (exactly-once across crashes and restarts).
- Time comes from an injected `TimeSource`; daily and weekly keys use the local calendar.
  `SystemTime.trusted()` pauses time-based rewards when the device clock jumps.
- Three rolling daily snapshots allow recovery from a damaged save.

## Battle loop

```
Compose BattleScreen ── builds BattlePlan (mode, key) ── BattleSession(Battle, atlases, backdrop)
        │                                                         ▲
        │ InputLatch (atomic press bits, stick, guard)            │ events (EventRing) → audio, haptics, VFX
        ▼                                                         │
BattleSurface: HandlerThread + its own Choreographer ─── each vsync:
        accumulate dt × speed → Battle.step() at a fixed 60 Hz (integer positions, 16 units per dp)
        → BattleRenderer.draw(interpolation alpha) via lockHardwareCanvas
        → publish HudFrame snapshot ─▶ Compose HUD polls it with withFrameNanos
```

- The engine is deterministic: same seed and inputs give the same state hash (tested).
- Headless AI-vs-AI runs at about 12,000× real time (tested; the brief requires 1,000×).
- Fighters are pre-rendered into per-part bitmap atlases at battle load and animated by a
  procedural rig; the backdrop is pre-rendered into parallax layers at half resolution.

## Content generation

All generators are pure functions of `(installSalt, content type, index, generator version)`;
see [PROCGEN.md](PROCGEN.md). Balance numbers live in `balance_v1.json`, written from the
`Balance` defaults by `./gradlew :game:writeBalance`; see [ECONOMY.md](ECONOMY.md).
