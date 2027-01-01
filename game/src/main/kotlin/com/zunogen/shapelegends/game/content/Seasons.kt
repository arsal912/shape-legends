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
        if (index == 0L) return SeasonSpec(0, "Ember Rift", Element.Fire, start, start + b.season.lengthDays)
        // Seasons are global to the install's calendar, not random per player, but still seeded per install.
        val r = SplitMix64(SplitMix64.seedFor(salt, "season", index, VERSION))
        var e = Element.entries[r.nextInt(6)]
        if (e == generate(index - 1, salt, b).element && index > 0) e = Element.entries[(e.ordinal + 1 + r.nextInt(5)) % 6]
        val name = WORD.getValue(e)[r.nextInt(4)] + " " + NOUN[r.nextInt(NOUN.size)]
        return SeasonSpec(index, name, e, start, start + b.season.lengthDays)
    }

    fun tier(xp: Long, b: Balance): Int = (xp / b.season.xpPerTier).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

    fun passTier(t: Int, b: Balance): PassTier {
        if (t > b.season.passTiers) return PassTier(t, RewardSpec(chests = 1, coins = 1500), false, "Bonus chest")
        val g = 1 + t / 10.0
        return when {
            t == b.season.passTiers -> PassTier(t, RewardSpec(gems = 200, cores = 5), true, "Season crown")
            t % 10 == 0 -> PassTier(t, RewardSpec(cores = 3, gems = 50), true, "3 Forge Cores")
            t % 5 == 0 -> PassTier(t, RewardSpec(gems = 40), false, "40 Gems")
            t % 2 == 0 -> PassTier(t, RewardSpec(essence = (30 * g).roundToLong()), false, "${(30 * g).roundToLong()} Essence")
            else -> PassTier(t, RewardSpec(coins = (800 * g).roundToLong()), false, "${(800 * g).roundToLong()} Coins")
        }
    }

    /** 50 generated rivals. Their score is a function of time into the season, so the board moves offline. */
    fun rivals(index: Long, salt: Long, b: Balance): List<Rival> {
        val r = SplitMix64(SplitMix64.seedFor(salt, "rivals", index, VERSION))
        return List(b.season.rivals) { i ->
            Rival(
                id = i, name = NameGen.player(r), avatarSeed = r.nextSeed32(), element = Element.entries[r.nextInt(6)],
                base = (r.nextDouble() * 1500).roundToLong(), rate = 600 + r.nextDouble() * 2600, curve = 0.75 + r.nextDouble() * 0.5,
            )
        }
    }

    /** Rival season XP after [days] (fractional) days of the season. */
    fun rivalScore(rv: Rival, days: Double): Long = (rv.base + rv.rate * days.coerceAtLeast(0.0).pow(rv.curve)).roundToLong()

    fun missions(index: Long, salt: Long, b: Balance): List<SeasonMission> {
        val r = SplitMix64(SplitMix64.seedFor(salt, "missions", index, VERSION))
        val spec = generate(index, salt, b)
        val pool = listOf(
            SeasonMission("wins", "Win 40 battles", "wins", 40, 1500),
            SeasonMission("featured", "Win 15 battles with a ${spec.element.label} Shape", "featuredWins", 15, 1500),
            SeasonMission("stages", "Clear 20 campaign stages", "stages", 20, 1200),
            SeasonMission("tower", "Climb 10 Tower floors", "tower", 10, 1200),
            SeasonMission("forge", "Forge 10 Shapes", "forged", 10, 1000),
            SeasonMission("ults", "Use 30 Ultimates", "ultimates", 30, 1000),
            SeasonMission("pg", "Land 25 Perfect Guards", "perfectGuards", 25, 1000),
            SeasonMission("challenges", "Complete 9 challenges", "challenges", 9, 1400),
            SeasonMission("levels", "Level up Shapes 60 times", "levels", 60, 1000),
        )
        val picked = pool.toMutableList()
        val out = ArrayList<SeasonMission>()
        out += picked.removeAt(1) // the featured-element mission is always there
        repeat(5) { out += picked.removeAt(r.nextInt(picked.size)) }
        return out
    }

    /** End-of-season reward by final rank (1-based) among the 51 entries. */
    fun endReward(rank: Int, tier: Int): RewardSpec {
        val gems = when {
            rank <= 1 -> 300L
            rank <= 3 -> 200L
            rank <= 10 -> 120L
            rank <= 25 -> 60L
            else -> 30L
        }
        return RewardSpec(gems = gems, coins = 2000L + 100L * tier, cores = if (rank <= 10) 3 else 1)
    }

    fun daysInto(localDayFraction: Double, spec: SeasonSpec): Double = localDayFraction - spec.startDay

    fun floorDay(x: Double): Long = floor(x).toLong()
}
