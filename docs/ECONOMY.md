# Economy

Every number below comes from `Balance` and is shipped as `app/src/main/assets/balance/balance_v1.json`
(regenerate with `./gradlew :game:writeBalance`; the app reads the file, so tuning needs no code
change). Currencies are `Long` with saturating arithmetic: they cap instead of wrapping.

`n` = campaign stage index (0-based), `g(n) = 1 + 0.1 n`, `L` = Shape level, `S` = stars.

## Sources

| Currency | Source | Amount |
|---|---|---|
| Coins | Campaign win | `240 × g(n)^1.3` |
| Coins | Tower floor (first clear only) | `260 × (1 + 0.06 f)^1.3`, ×2 elite, ×3 boss |
| Coins | Arena win | `600 + 600 × tier / 4` |
| Coins | Daily challenge (first, once per day) | 2.5 × the current stage's Coins |
| Coins | Daily login, quests, quest chests, chests, pass tiers, Gem exchange (100 → 10,000) | see Meta.kt / Seasons.kt |
| Gems | First clears | 10, bosses 40 |
| Gems | Tower milestones (every 10th floor) | `50 + 10 × (floor / 10 − 1)` plus 2 Cores |
| Gems | Arena rank rewards (first time per division) | 50, Legend levels 100 |
| Gems | Daily login, achievements (10 × tier), challenges, season rank (50–300), player level-ups (100) | |
| Essence | Campaign win | `10 + 1.4 n` |
| Essence | Recycling | 10/25/60/150/400 by rarity + 20 per star + 1 per level |
| Forge Cores | First clears (1), login, chapter chests, pass, Gem exchange (150 → 5) | |
| Arena Tickets | 10 free per day; extra tickets from the Gem exchange (30 → 5) and the Arena unlock gift (10) | |
| Season XP | Campaign 80, Tower 30, Arena 60, Challenge 40 per win; missions 100–200; quests | +20% when the team has the featured element |

## Sinks

| Sink | Cost |
|---|---|
| Level up L → L + 1 | `100 × L` Coins (arithmetic series, O(1) for any jump) |
| Ascend S → S + 1 | `90 × max(S,1) + 2 × S²` Essence; level cap = `20 + 10 S` |
| Skill level up | `1,500 × level` Coins and `20 × level` Essence; skill cap = `3 + S` |
| Forge | 1 Core, or 9 for ten; one free forge per day; pity at 50 |
| Fusion | 5,000 Coins |
| Shape slots | 400 Gems for +10 |
| Arena refresh | free every 10 minutes, otherwise 20 Gems |

## Difficulty

- Stage power `P(n) = 460 × (1 + 0.08 n)^1.9`, ramping 0.85 → 1.05 inside a chapter; bosses × 1.08.
- Enemy AI skill `0.05 + 0.6 × (1 − e^(−n/200))` (+0.05 for bosses), so it approaches 0.65. Tower
  floors use the same curve at twice the pace; challenges add 0.05 per difficulty tier.
- After 3 losses on a stage, a free +10% Boost unlocks for it.

## Simulator

`game/src/main/kotlin/.../balance/EconomySim.kt` plays the campaign the way an average player
would:
- real headless battles with the player AI at skill 0.5;
- the game's own rewards and claims (daily login, quests, quest chests, achievements, season pass
  and missions, inbox, chests, free forge);
- simple spending: Gems to Cores, forge, recycle all but the best six, ascend at the cap, level
  the weakest team member, skills with what is left.

It grinds the previous stage after each loss and counts a **wall** when a stage takes more than
20 attempts.

```bash
./gradlew :game:economySim --args="2000 25"
```

The full output is in [economy-report/sim-2000-stages.txt](economy-report/sim-2000-stages.txt).
Latest run (25 battles per day):

| | Result |
|---|---|
| Stages | 2,000 in 11,422 battles (≈ 457 play days), 11 s |
| Player power ÷ stage target | 0.81–0.97 from stage 100 to 2,000, with no downward drift |
| Walls (> 20 attempts on one stage) | 44 (2.2%); none at stages ≤ 300 except stage 300 and 339 |

### What the tuning changed

The first run hit 83 walls in 300 stages. Three causes were found and fixed:

1. Enemy AI skill reached 0.9 by stage 100, so an average player lost at equal power. Now it levels
   off at 0.65.
2. The power scale was about 25% too high for a player who spends normally, so `p0` went from
   820 to 460 and the boss multiplier from 1.15 to 1.08.
3. Past stage 400, Essence was the bottleneck while Coins piled up, so the quadratic ascend cost
   went from 6 to 2 and Essence per stage from 0.8 to 1.4.

Passive skill effects are now capped. Without a cap, very high levels could pass 100% damage
reduction.

### Open issues

- **Coins overflow late.** Past stage 1,200 the bot holds hundreds of millions of Coins, and Essence
  becomes the limit around stage 1,500. A late-game Coin sink (for example Coins → Essence, or
  more skill levels) would help.
- **Single-stage walls.** The remaining walls are specific matchups that the average-skill bot
  loses even at 1.0–1.2× power. A real player can change team or element. "Power" is linear in
  stats while damage is `atk² / (atk + def)`, so attack-heavy teams are stronger than their power
  number suggests.
