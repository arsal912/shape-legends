# Procedural generation

## Randomness

- **Mulberry32** (`procgen/Mulberry32.kt`) draws a Shape's look. It is a bit-exact port of the
  design's JavaScript `Component.rng`, so the same seed gives the same Shape on the canvas and in
  the game. `GenomeParityTest` checks this against `game/src/test/resources/golden/genome_v1.json`,
  written by `tools/procgen_golden.mjs` from the design's own code.
- **SplitMix64** seeds everything else: `SplitMix64.seedFor(salt, type, index, version)` mixes the
  install salt (created once on first launch), a content type string, the index and the
  generator version.

## Generators

| Content | Entry point | Key |
|---|---|---|
| Shape genome v1 | `GenomeGenerator.generate(seed, forceElement, forceClass, forceRarity)` | 32-bit seed. Fixed draw order: element, class, rarity, body, pattern (2), eyes, mouth, limbs, head, back (2), weapon (2), palette, size, epithet (2), name (3 per try). Locks apply after the draw so locked and unlocked Shapes share the same sequence. |
| Campaign stage | `StageGenerator.generate(index, salt, b)` | chapter = index / 10; stage 10 of each chapter is a boss. Power `P(n) = p0 (1 + a n)^k` with an in-chapter ramp. |
| Tower floor | `TowerGenerator.generate(floor, salt, b)` | every 5th floor elite, every 10th a boss with a milestone; modifiers 0, 1, 2 then 3 as floors rise. |
| Arena opponents | `ArenaGenerator.opponents(rating, refreshIndex, day, salt, b)` | three rivals (easier, even, harder) inside the rating window; Elo K = 32; tiers with two divisions, then Legend N. |
| Challenges | `ChallengeGenerator.daily(day)`, `weekly(week)`, `trial(day)` | three dailies per local date, a boss gauntlet per ISO week, a 3-day trial. |
| Season | `SeasonGenerator.generate(index, salt, b)` | index = floor((localDay − epoch) / 28). Seasons 1 and 2 are the design's Ember Rift and Tidal Crown; later ones use a seeded element order that never repeats back to back. Pass tiers, weekly missions and 50 rivals are generated per season. |
| Names | `NameGen.player(r)` | syllable tables, filtered by `ShapeData.BANNED`. |

## Generator versions

Each generator has a `VERSION` constant that is part of its seed. Content a player has already
seen or cleared must not change, so bump a version only together with a save migration that
records what was generated before.

## Adding parts

1. Add the part to the design's ShapeFighter component and to `ShapeData.kt` in the same order.
2. Regenerate the golden file: `node tools/procgen_golden.mjs`.
3. Bump `Genome` version (`v`) if existing seeds would draw differently, and migrate saves.
4. Run `./gradlew :game:test`; `GenomeParityTest` and `PropertyTest` must pass.

## Guarantees (tested)

- 10,000 genome seeds are valid, deterministic and pass the name blocklist.
- 10,000 stages plus indices 1, 10⁶, 10⁹ and `Long.MAX_VALUE / 2` produce valid teams, finite
  power, compatible modifiers and three goals; battles at those indices keep finite HP.
- Tower floors, arena ratings up to 10⁶, 400 days of challenges and 10⁹ seasons are valid.
