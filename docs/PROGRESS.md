# Progress

_Updated 2 January 2027 · branch `build/foundation`_

## Done

| Area | State |
|---|---|
| Design audit, tokens, fonts, icons | `DESIGN_AUDIT.md`, `design/tokens.json` → `ZunoTokens.kt`, Russo One + Rubik subsets, adaptive icon |
| Procgen | Mulberry32 parity with the design JS (golden test); genomes, stages, tower, arena, challenges, seasons, names; 10,000-seed and extreme-index tests |
| Battle | Deterministic 60 Hz engine, AI, all 10 modifiers, skills, Ultimates, tag, statuses; SurfaceView renderer with procedural rig; HUD, floating or fixed stick, layout editor, pause, results; training mode with dummy behaviours and hitboxes |
| Screens | Every design screen S01–S96 is implemented and reachable (S95 is the component catalog; its pop-ups are used across the game) |
| Meta | Forge, Fusion, Recycle, level up, ascend, skills, skins, Shapedex, compare, quests, achievements, shop, chests, inventory, inbox, daily login, feature unlocks, profile, titles, frames |
| Modes | Campaign, Endless Tower, Arena (Elo, ranks, tickets, log, rank changes), Challenges (daily, weekly gauntlet, trial), Seasons (pass, weekly missions, rivals, rollover, end and intro screens) |
| Persistence | Atomic JSON save with SHA-256, exactly-once claims, rolling snapshots, export/import, reset, migrations |
| Time | Local-calendar resets, DST-safe timers, season rollover after long absences, clock-jump guard |
| Audio | 50 synthesized sound effects and fighter shouts, 3 music loops; volume settings, ducking, focus, background pause |
| Settings | All options work: audio, graphics, controls, gameplay, accessibility (reduce motion, larger text, colour-blind patterns), reminders, data, about |
| Balance | Economy simulator and tuning (see ECONOMY.md) |
| Release | R8 release AAB builds; minified build verified on the emulator; RELEASE.md, privacy policy, listing copy, credits |

## Tests (latest run)

- `:game:test`: 33 tests in 8 classes, all green (one of them, `EngineProbe`, prints win rates for tuning).
- `:app:testDebugUnitTest`: 9 tests in 2 classes, all green.
- Lint: 0 errors.
- Monkey: 24,987 events, 0 game crashes or ANRs.

## Not done yet (honest list)

1. **UI test suites** required by the brief: the Compose "no dead buttons" test, Back-navigation
   tests, end-to-end flows, and Roborazzi screenshot tests.
2. **Performance tooling:** a Macrobenchmark module, a Baseline Profile, battle frame-time
   measurements. Cold start measured at 2.4 s on the emulator, over the 1.5 s budget.
3. **Device matrix:** tablet, foldable and 640×360 checks; low-storage check; LeakCanary; detekt.
4. **Strings** are written directly in Kotlin instead of `strings.xml`, so the game is English-only
   and the "strings → resources" tool is not there.
5. **Balance open issues:** Coins overflow after about stage 1,200; about 2% of stages are hard
   matchups for an average-skill bot (see ECONOMY.md).
6. **Avatars and fighter look:** you asked to change the player avatars. Waiting for your
   direction.
7. **Keystore and privacy-policy hosting:** yours to do (see RELEASE.md).

## Deviations

See [DESIGN_DEVIATIONS.md](DESIGN_DEVIATIONS.md).
