package com.zunogen.shapelegends.game.content

import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.balance.RewardSpec
import com.zunogen.shapelegends.game.model.Element
import com.zunogen.shapelegends.game.model.Rarity
import com.zunogen.shapelegends.game.procgen.Genome
import com.zunogen.shapelegends.game.procgen.SplitMix64
import kotlinx.serialization.Serializable
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

// ---- Endless Tower (S61) --------------------------------------------------------------------------

data class TowerFloorSpec(
    val floor: Long,
    val elite: Boolean,
    val boss: Boolean,
    val element: Element,
    val timeOfDay: Int,
    val targetPower: Long,
    val enemies: List<EnemySpec>,
    val modifiers: List<Modifier>,
    val reward: RewardSpec,
    /** Every 10th floor also pays a milestone reward on its first clear. */
    val milestone: RewardSpec?,
    val difficulty: Double,
) {
    val tag: String? get() = if (boss) "BOSS" else if (elite) "ELITE" else null
}

object TowerGenerator {
    const val VERSION = 1

    fun isBoss(floor: Long, b: Balance) = floor % b.tower.bossEvery == 0L
    fun isElite(floor: Long, b: Balance) = !isBoss(floor, b) && floor % b.tower.eliteEvery == 0L

    private fun mult(floor: Long, b: Balance) = when {
        isBoss(floor, b) -> b.tower.bossMultiplier
        isElite(floor, b) -> b.tower.eliteMultiplier
        else -> 1.0
    }

    /** P(f) = p0 × (1 + a·f)^k, times the elite or boss multiplier. */
    fun targetPower(floor: Long, b: Balance): Double = b.tower.p0 * (1 + b.tower.a * floor).pow(b.tower.k) * mult(floor, b)

    fun teamSize(floor: Long): Int = when {
        floor < 3 -> 1
        floor < 10 -> 2
        else -> 3
    }

    /** Modifiers grow with height: none below floor 5, then 1, 2 and finally 3. */
    fun modifierCount(floor: Long): Int = when {
        floor < 5 -> 0
        floor < 15 -> 1
        floor < 40 -> 2
        else -> 3
    }

    fun reward(floor: Long, b: Balance): RewardSpec {
        val t = b.tower
        val m = when { isBoss(floor, b) -> 3; isElite(floor, b) -> 2; else -> 1 }
        val coins = t.coinsBase * (1 + t.coinsGrowth * floor).pow(t.coinsExponent) * m
        val essence = t.essenceBase.toDouble() + floor.toDouble() * m
        return RewardSpec(
            coins = coins.roundToLong(), essence = essence.roundToLong(),
            playerXp = t.playerXpBase * m, seasonXp = t.seasonXp,
        )
    }

    fun milestone(floor: Long, b: Balance): RewardSpec? {
        if (!isBoss(floor, b)) return null
        val step = floor / b.tower.bossEvery - 1
        val gems = b.tower.milestoneGems.toDouble() + b.tower.milestoneGemsStep.toDouble() * step
        return RewardSpec(gems = gems.roundToLong(), cores = b.tower.milestoneCores)
    }

    fun generate(floor: Long, salt: Long, b: Balance): TowerFloorSpec {
        require(floor >= 1) { "floors start at 1" }
        val r = SplitMix64(SplitMix64.seedFor(salt, "tower", floor, VERSION))
        val element = Element.entries[r.nextInt(Element.entries.size)]
        val boss = isBoss(floor, b)
        val elite = isElite(floor, b)
        val target = targetPower(floor, b)
        val forceRarity = when {
            boss -> null
            elite -> if (floor >= 25) Rarity.Legendary else Rarity.Epic
            else -> null
        }
        val enemies = EnemyBuilder.team(
            r.nextLong(), target, teamSize(floor), b, element, 0.6, floor * 2,
            bossLeader = boss, bossRarity = if (floor >= 50) Rarity.Mythic else Rarity.Legendary, forceRarity = forceRarity,
        )
        val mods = Modifiers.roll(modifierCount(floor), Modifiers.ALL, { r.nextInt(it) }, { element })
        // Tower floors use the campaign AI curve at twice the pace: floors climb faster than stages.
        val diff = StageGenerator.difficulty(floor * 2, b) + if (boss) b.campaign.aiBossBonus else 0.0
        return TowerFloorSpec(
            floor, elite, boss, element, r.nextInt(3), target.roundToLong(), enemies, mods,
            reward(floor, b), milestone(floor, b), diff.coerceAtMost(1.0),
        )
    }
}

// ---- Arena (S62, S63) -----------------------------------------------------------------------------

@Serializable
data class ArenaOpponent(
    val slot: Int,
    val label: String,
    val name: String,
    val rating: Int,
    val leader: Genome,
    val team: List<EnemySpec>,
    val power: Long,
    val winDelta: Int,
    val lossDelta: Int,
)

/** A rank: tier name plus division, or Legend N above the last tier. [order] compares ranks. */
data class ArenaRank(val tier: String, val division: Int, val legend: Long, val order: Long) {
    val name: String get() = if (legend > 0) "Legend $legend" else "$tier ${if (division == 1) "I" else "II"}"
    val isLegend get() = legend > 0
}

object ArenaGenerator {
    const val VERSION = 1

    /** Each tier has two divisions (II then I); above [legendStart], one Legend level per [legendStep]. */
    fun rank(rating: Int, b: Balance): ArenaRank {
        val a = b.arena
        if (rating >= a.legendStart) {
            val lv = (rating - a.legendStart).toLong() / a.legendStep + 1
            return ArenaRank("Legend", 0, lv, a.tiers.size * 2L + lv)
        }
        val i = a.tiers.indexOfLast { rating >= it.minRating }.coerceAtLeast(0)
        val lo = a.tiers[i].minRating
        val hi = a.tiers.getOrNull(i + 1)?.minRating ?: a.legendStart
        // Bronze starts at 0 but its divisions split at 100 below Silver, like every other band.
        val mid = if (i == 0) hi - 100 else (lo + hi) / 2
        val div = if (rating >= mid) 1 else 2
        return ArenaRank(a.tiers[i].name, div, 0, i * 2L + (2 - div))
    }

    /** Rating where the next rank starts. */
    fun nextRankAt(rating: Int, b: Balance): Int {
        val a = b.arena
        if (rating >= a.legendStart) return a.legendStart + (((rating - a.legendStart) / a.legendStep) + 1) * a.legendStep
        val i = a.tiers.indexOfLast { rating >= it.minRating }.coerceAtLeast(0)
        val lo = a.tiers[i].minRating
        val hi = a.tiers.getOrNull(i + 1)?.minRating ?: a.legendStart
        val mid = if (i == 0) hi - 100 else (lo + hi) / 2
        return if (rating < mid) mid else hi
    }

    /** Rating where the current rank started (for progress bars). */
    fun rankStartAt(rating: Int, b: Balance): Int {
        val a = b.arena
        if (rating >= a.legendStart) return a.legendStart + ((rating - a.legendStart) / a.legendStep) * a.legendStep
        val i = a.tiers.indexOfLast { rating >= it.minRating }.coerceAtLeast(0)
        val lo = a.tiers[i].minRating
        val hi = a.tiers.getOrNull(i + 1)?.minRating ?: a.legendStart
        val mid = if (i == 0) hi - 100 else (lo + hi) / 2
        return if (rating < mid) (if (i == 0) 0 else lo) else mid
    }

    fun expected(me: Int, opp: Int): Double = 1.0 / (1.0 + 10.0.pow((opp - me) / 400.0))

    /** Elo with K from balance; every fight moves the rating by at least 1. */
    fun winDelta(me: Int, opp: Int, b: Balance): Int = (b.arena.kFactor * (1 - expected(me, opp))).roundToInt().coerceAtLeast(1)
    fun lossDelta(me: Int, opp: Int, b: Balance): Int = (b.arena.kFactor * expected(me, opp)).roundToInt().coerceAtLeast(1)

    fun powerFor(rating: Int, b: Balance): Double {
        val r = rating.coerceAtLeast(100).toDouble()
        return b.arena.powerPerRating * r * (r / 1000.0).pow(b.arena.powerExponent)
    }

    fun difficulty(rating: Int, b: Balance): Double {
        val o = rank(rating, b).order.toDouble()
        return (0.3 + 0.05 * o).coerceAtMost(0.95)
    }

    private val LABELS = listOf("EASIER", "EVEN", "HARDER")
    private val RARITY = listOf(Rarity.Rare, Rarity.Epic, Rarity.Legendary)

    /** Three opponents around your rating. Same inputs, same opponents. */
    fun opponents(rating: Int, refreshIndex: Long, day: Long, salt: Long, b: Balance): List<ArenaOpponent> {
        val r = SplitMix64(SplitMix64.seedFor(salt, "arena", day * 1_000_003 + refreshIndex, VERSION))
        return List(3) { i ->
            val offset = b.arena.offsets.getOrElse(i) { 0 } + r.nextInt(b.arena.jitter.coerceAtLeast(1))
            val opp = (rating + offset).coerceAtLeast(0)
            val element = Element.entries[r.nextInt(Element.entries.size)]
            val target = powerFor(opp, b)
            val team = EnemyBuilder.team(r.nextLong(), target, 3, b, element, 0.5, (opp / 20).toLong(), forceRarity = RARITY[i])
            ArenaOpponent(
                i, LABELS[i], team.first().genome.name, opp, team.first().genome, team,
                team.sumOf { it.power(b) }, winDelta(rating, opp, b), lossDelta(rating, opp, b),
            )
        }
    }
}

// ---- Challenges (S64, S65) ------------------------------------------------------------------------

enum class ChallengeKind { Daily, Weekly, Trial }

@Serializable
data class ChallengeSpec(
    val id: String,
    val kind: ChallengeKind,
    val name: String,
    val modifiers: List<Modifier>,
    /** 1..3 flames. */
    val tier: Int,
    val element: Element,
    val reward: RewardSpec,
    /** Weekly gauntlet: how many boss teams to beat, one per battle. */
    val steps: Int = 1,
    /** Last local day this challenge is open (inclusive). */
    val endsDay: Long,
)

object ChallengeGenerator {
    const val VERSION = 1

    private val NAMES: Map<ModifierKind, List<String>> = mapOf(
        ModifierKind.BurningGround to listOf("Scorched Floor", "Hot Footing"),
        ModifierKind.IronSkin to listOf("Iron Wall Brawl", "Steel Hide"),
        ModifierKind.Overcharge to listOf("Power Surge", "Overcharged"),
        ModifierKind.LowGravity to listOf("Moon Bounce", "Feather Fall"),
        ModifierKind.GlassCannon to listOf("Glass Cannon Clash", "Shatter Duel"),
        ModifierKind.SpeedRush to listOf("Speed Rush", "Fast Forward"),
        ModifierKind.ElementalStorm to listOf("Storm of %s"),
        ModifierKind.Silence to listOf("Silent Duel", "Quiet Fists"),
        ModifierKind.BossRush to listOf("Boss Rush", "Giant Slayer"),
        ModifierKind.TinyTitans to listOf("Tiny Titans", "Pocket Brawl"),
    )
    private val STORM = mapOf(
        Element.Fire to "Embers", Element.Water to "Tides", Element.Earth to "Stones",
        Element.Air to "Gales", Element.Light to "Dawn", Element.Shadow to "Shadows",
    )

    private fun nameFor(m: Modifier, r: SplitMix64): String {
        val list = NAMES.getValue(m.kind)
        val base = list[r.nextInt(list.size)]
        return if (m.kind == ModifierKind.ElementalStorm) base.format(STORM.getValue(m.element ?: Element.Fire)) else base
    }

    private val DAILY_POOL = ModifierKind.entries.filter { it != ModifierKind.BossRush }

    fun daily(day: Long, salt: Long, b: Balance, progress: Long): List<ChallengeSpec> {
        val r = SplitMix64(SplitMix64.seedFor(salt, "challenge-d", day, VERSION))
        val used = HashSet<ModifierKind>()
        return List(3) { i ->
            val element = Element.entries[r.nextInt(Element.entries.size)]
            var first: ModifierKind
            do { first = DAILY_POOL[r.nextInt(DAILY_POOL.size)] } while (first in used)
            used += first
            val mods = mutableListOf(Modifier(first, if (first == ModifierKind.ElementalStorm) element else null))
            if (i > 0 && r.nextDouble() < 0.6) {
                val extra = Modifiers.roll(1, DAILY_POOL.filter { Modifiers.compatible(it, first) }, { r.nextInt(it) }, { element })
                mods += extra
            }
            val tier = when (i) { 0 -> 1; 1 -> 2; else -> 2 + r.nextInt(2) }
            val reward = when (i) {
                0 -> RewardSpec(coins = (StageGenerator.reward(progress, b).coins * b.challenges.dailyCoinsFactor).roundToLong())
                1 -> RewardSpec(gems = b.challenges.dailyGems)
                else -> RewardSpec(cores = b.challenges.dailyCores)
            }.copy(seasonXp = b.challenges.seasonXp, playerXp = b.challenges.playerXp)
            ChallengeSpec("d:$day:$i", ChallengeKind.Daily, nameFor(mods.first(), r), mods, tier, element, reward, endsDay = day)
        }
    }

    fun weekly(week: Long, salt: Long, b: Balance): ChallengeSpec {
        val r = SplitMix64(SplitMix64.seedFor(salt, "challenge-w", week, VERSION))
        val element = Element.entries[r.nextInt(Element.entries.size)]
        val extra = Modifiers.roll(1, Modifiers.ALL.filter { it != ModifierKind.BossRush && Modifiers.compatible(it, ModifierKind.BossRush) }, { r.nextInt(it) }, { element })
        val name = listOf("Boss Rush Gauntlet", "Titan Gauntlet", "Crown Gauntlet")[r.nextInt(3)]
        return ChallengeSpec(
            "w:$week", ChallengeKind.Weekly, name, listOf(Modifier(ModifierKind.BossRush)) + extra, 3, element,
            RewardSpec(chests = 1, seasonXp = b.challenges.seasonXp * 2, playerXp = b.challenges.playerXp * 2),
            steps = b.challenges.weeklyBosses, endsDay = week + 6,
        )
    }

    /** Trials rotate every few days from the season epoch. */
    fun trialBlock(day: Long, b: Balance): Long = Math.floorDiv(day - b.season.epochDay, b.challenges.trialDays.toLong())

    fun trial(day: Long, salt: Long, b: Balance): ChallengeSpec {
        val block = trialBlock(day, b)
        val r = SplitMix64(SplitMix64.seedFor(salt, "challenge-t", block, VERSION))
        val element = Element.entries[r.nextInt(Element.entries.size)]
        val pool = Modifiers.ALL.filter { it != ModifierKind.BossRush }
        val mods = Modifiers.roll(2, pool, { r.nextInt(it) }, { element })
        val end = b.season.epochDay + (block + 1) * b.challenges.trialDays - 1
        return ChallengeSpec(
            "t:$block", ChallengeKind.Trial, nameFor(mods.first(), r).removeSuffix(" Trial") + " Trial", mods, 3, element,
            RewardSpec(gems = b.challenges.trialGems, seasonXp = b.challenges.seasonXp, playerXp = b.challenges.playerXp), endsDay = end,
        )
    }

    fun byId(id: String, day: Long, week: Long, salt: Long, b: Balance, progress: Long): ChallengeSpec? = when {
        id.startsWith("d:") -> daily(day, salt, b, progress).firstOrNull { it.id == id }
        id.startsWith("w:") -> weekly(week, salt, b).takeIf { it.id == id }
        id.startsWith("t:") -> trial(day, salt, b).takeIf { it.id == id }
        else -> null
    }

    /** The enemy team for a challenge battle. [step] picks the boss in a weekly gauntlet. */
    fun enemies(c: ChallengeSpec, step: Int, salt: Long, b: Balance, progress: Long): List<EnemySpec> {
        val r = SplitMix64(SplitMix64.seedFor(salt, "challenge-e:${c.id}", step.toLong(), VERSION))
        val base = StageGenerator.targetPower(progress, b)
        return when (c.kind) {
            ChallengeKind.Weekly -> {
                val target = base * b.challenges.weeklyBossPower * (1 + 0.05 * step)
                EnemyBuilder.team(r.nextLong(), target, 2, b, c.element, 0.5, progress, bossLeader = true)
            }
            ChallengeKind.Trial -> EnemyBuilder.team(r.nextLong(), base * b.challenges.trialPower, 3, b, c.element, 0.85, progress)
            ChallengeKind.Daily -> EnemyBuilder.team(r.nextLong(), base * b.challenges.tierPower[(c.tier - 1).coerceIn(0, 2)], 3, b, c.element, 0.85, progress)
        }
    }

    fun difficulty(c: ChallengeSpec, progress: Long, b: Balance): Double =
        (StageGenerator.difficulty(progress, b) + 0.05 * (c.tier - 1)).coerceAtMost(1.0)
}
