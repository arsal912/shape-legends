package com.zunogen.shapelegends.game.content

import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.balance.RewardSpec
import com.zunogen.shapelegends.game.model.Element
import com.zunogen.shapelegends.game.procgen.NameGen
import com.zunogen.shapelegends.game.procgen.SplitMix64
import kotlinx.serialization.Serializable
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToLong

@Serializable
data class SeasonSpec(
    val index: Long,
    val name: String,
    val element: Element,
    val startDay: Long,
    val endDay: Long,
) {
    /** "Season 1" is index 0. */
    val number: Long get() = index + 1
}

/** One pass tier's reward. Tiers past the last are bonus tiers, each a bonus chest. */
@Serializable
data class PassTier(val tier: Int, val reward: RewardSpec, val big: Boolean, val label: String)

@Serializable
data class Rival(val id: Int, val name: String, val avatarSeed: Long, val element: Element, val base: Long, val rate: Double, val curve: Double)

@Serializable
data class SeasonMission(val id: String, val text: String, val metric: String, val goal: Long, val xp: Long)

object SeasonGenerator {
    const val VERSION = 1
    private val WORD = mapOf(
        Element.Fire to listOf("Ember", "Blaze", "Inferno", "Cinder"),
        Element.Water to listOf("Tidal", "Frost", "Abyssal", "Coral"),
        Element.Earth to listOf("Granite", "Verdant", "Quake", "Canyon"),
        Element.Air to listOf("Gale", "Sky", "Tempest", "Zephyr"),
        Element.Light to listOf("Dawn", "Radiant", "Prism", "Solar"),
        Element.Shadow to listOf("Umbra", "Eclipse", "Void", "Midnight"),
    )
    private val NOUN = listOf("Rift", "Surge", "Crown", "Frontier", "Reign", "Legacy", "Storm", "Uprising", "Covenant", "Odyssey")

    fun indexFor(localDay: Long, b: Balance): Long =
        Math.floorDiv(localDay - b.season.epochDay, b.season.lengthDays.toLong()).coerceAtLeast(0)

    fun generate(index: Long, salt: Long, b: Balance): SeasonSpec {
        val start = b.season.epochDay + index * b.season.lengthDays
        val end = start + b.season.lengthDays
        // The first two seasons are the ones drawn in the design.
        if (index == 0L) return SeasonSpec(0, "Ember Rift", Element.Fire, start, end)
        if (index == 1L) return SeasonSpec(1, "Tidal Crown", Element.Water, start, end)
        val e = elementOf(index, salt)
        val r = SplitMix64(SplitMix64.seedFor(salt, "season", index, VERSION))
        val name = WORD.getValue(e)[r.nextInt(4)] + " " + NOUN[r.nextInt(NOUN.size)]
        return SeasonSpec(index, name, e, start, end)
    }

    /**
     * From season 3 on, every block of six seasons uses each element once, in a seeded order. If a
     * block would start with the element the previous one ended on, its first two swap, so the
     * featured element never repeats back to back. No recursion, so any index is cheap.
     */
    private fun elementOf(index: Long, salt: Long): Element {
        val i = index - 2
        val block = i / 6
        val perm = blockOrder(block, salt)
        val prevLast = if (block == 0L) Element.Water else blockOrder(block - 1, salt)[5]
        if (perm[0] == prevLast) { val t = perm[0]; perm[0] = perm[1]; perm[1] = t }
        return perm[(i % 6).toInt()]
    }

    private fun blockOrder(block: Long, salt: Long): Array<Element> {
        val r = SplitMix64(SplitMix64.seedFor(salt, "season-block", block, VERSION))
        val a = Element.entries.toTypedArray()
        for (k in a.size - 1 downTo 1) { val j = r.nextInt(k + 1); val t = a[k]; a[k] = a[j]; a[j] = t }
        return a
    }

    fun tier(xp: Long, b: Balance): Int = (xp / b.season.xpPerTier).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

    /** Pass rewards from the design: chests on every 5th and 10th tier, otherwise Coins, Gems, Essence and Cores in turn. */
    fun passTier(t: Int, b: Balance): PassTier {
        if (t > b.season.passTiers) return PassTier(t, RewardSpec(bonusChests = 1), false, "Bonus chest")
        return when {
            t % 10 == 0 -> PassTier(t, RewardSpec(legendaryChests = 1), true, "Legendary chest")
            t % 5 == 0 -> PassTier(t, RewardSpec(chests = 1), true, "Epic chest")
            t % 4 == 1 -> PassTier(t, RewardSpec(coins = 300L + t * 100L), false, "%,d".format(300L + t * 100L))
            t % 4 == 2 -> PassTier(t, RewardSpec(gems = 10L + t), false, "${10 + t}")
            t % 4 == 3 -> PassTier(t, RewardSpec(essence = 20L + t * 2L), false, "${20 + t * 2}")
            else -> PassTier(t, RewardSpec(cores = 1), false, "1 Core")
        }
    }

    /** 50 generated rivals. Their score is a function of time into the season, so the board moves offline. */
    fun rivals(index: Long, salt: Long, b: Balance): List<Rival> {
        val r = SplitMix64(SplitMix64.seedFor(salt, "rivals", index, VERSION))
        return List(b.season.rivals) { i ->
            Rival(
                id = i, name = NameGen.player(r), avatarSeed = r.nextSeed32(), element = Element.entries[r.nextInt(6)],
                base = (r.nextDouble() * 600).roundToLong(), rate = 250 + r.nextDouble() * 1950, curve = 0.85 + r.nextDouble() * 0.3,
            )
        }
    }

    /** Rival season points after [days] (fractional) days of the season. */
    fun rivalScore(rv: Rival, days: Double): Long = (rv.base + rv.rate * days.coerceAtLeast(0.0).pow(rv.curve)).roundToLong()

    private class MissionTemplate(val id: String, val text: String, val metric: String, val goal: Long, val xp: Long, val feature: String? = null)

    private val POOL = listOf(
        MissionTemplate("wins", "Win %d battles", "wins", 20, 120),
        MissionTemplate("stages", "Clear %d campaign stages", "stages", 5, 100),
        MissionTemplate("stars", "Earn %d campaign stars", "stars", 12, 100),
        MissionTemplate("pg", "Land %d Perfect Guards", "perfectGuards", 20, 150),
        MissionTemplate("ults", "Use %d Ultimates", "ultimates", 30, 150),
        MissionTemplate("levels", "Level up Shapes %d times", "levels", 15, 100),
        MissionTemplate("kos", "Knock out %d enemies", "kos", 30, 100),
        MissionTemplate("combo", "Reach a 10-hit combo %d times", "combo10", 5, 120),
        MissionTemplate("forge", "Forge %d Shapes", "forged", 5, 100, "forge"),
        MissionTemplate("tower", "Climb %d Tower floors", "tower", 5, 200, "tower"),
        MissionTemplate("challenges", "Complete %d challenges", "challenges", 3, 120, "challenges"),
        MissionTemplate("arena", "Win %d Arena fights", "arena", 8, 200, "arena"),
    )

    /**
     * Weekly season missions (S72). The featured-element mission is always there; the rest come
     * from the pool, skipping modes the player has not unlocked yet.
     */
    fun missions(index: Long, week: Int, salt: Long, b: Balance, unlocked: (String) -> Boolean): List<SeasonMission> {
        val r = SplitMix64(SplitMix64.seedFor(salt, "missions", index * 8 + week, VERSION))
        val spec = generate(index, salt, b)
        fun scaled(g: Long) = (g * (0.8 + r.nextDouble() * 0.4)).roundToLong().coerceAtLeast(1)
        val featuredGoal = scaled(10)
        val out = ArrayList<SeasonMission>()
        out += SeasonMission("featured", "Win $featuredGoal battles with ${spec.element.label} Shapes", "featuredWins", featuredGoal, 120)
        val pool = POOL.filter { it.feature == null || unlocked(it.feature) }.toMutableList()
        while (out.size < b.season.missionsPerWeek && pool.isNotEmpty()) {
            val m = pool.removeAt(r.nextInt(pool.size))
            val g = scaled(m.goal)
            out += SeasonMission(m.id, m.text.format(g), m.metric, g, m.xp)
        }
        return out
    }

    /** Season-end reward by final rank (1-based) among the 51 entries (S73). */
    fun endReward(rank: Int): RewardSpec = when {
        rank <= 1 -> RewardSpec(legendaryChests = 1)
        rank <= 5 -> RewardSpec(gems = 300)
        rank <= 10 -> RewardSpec(gems = 200)
        rank <= 25 -> RewardSpec(gems = 100)
        else -> RewardSpec(gems = 50)
    }

    val END_TIERS = listOf(1 to "Top 1", 5 to "Top 5", 10 to "Top 10", 25 to "Top 25", Int.MAX_VALUE to "Everyone")

    fun daysInto(localDayFraction: Double, spec: SeasonSpec): Double = localDayFraction - spec.startDay

    fun floorDay(x: Double): Long = floor(x).toLong()
}
