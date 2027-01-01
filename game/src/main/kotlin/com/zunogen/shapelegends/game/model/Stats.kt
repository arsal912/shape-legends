package com.zunogen.shapelegends.game.model

import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.procgen.Genome
import com.zunogen.shapelegends.game.procgen.SplitMix64
import kotlinx.serialization.Serializable
import kotlin.math.roundToLong

/** A fighter's combat stats at a given level and star count. */
@Serializable
data class Stats(
    val hp: Long,
    val atk: Long,
    val def: Long,
    val spd: Int,
    val crit: Double,
    val energyRegen: Double,
) {
    fun power(b: Balance): Long = Formulas.power(this, b)
}

object Formulas {
    /** Multipliers from the genome's seeded ±variance, in order hp, atk, def. */
    fun variance(genome: Genome, b: Balance): DoubleArray {
        val r = SplitMix64(genome.seed xor 0x5A7A7L)
        val v = b.stats.genomeVariance
        return DoubleArray(3) { 1.0 + v * (2 * r.nextDouble() - 1) }
    }

    fun levelCap(stars: Int, b: Balance): Int = b.stats.levelCapBase + b.stats.levelCapPerStar * stars

    fun skillCap(stars: Int, b: Balance): Int = b.stats.skillCapBase + stars

    fun stats(genome: Genome, level: Int, stars: Int, b: Balance, boost: Double = 1.0): Stats {
        val base = b.stats.classBase.getValue(genome.shapeClass.label)
        val rar = b.stats.rarityMultiplier[genome.rarity.ordinal]
        val growth = 1.0 + b.stats.growth * (level - 1).coerceAtLeast(0)
        val star = 1.0 + b.stats.starBonus * stars
        val v = variance(genome, b)
        val m = rar * growth * star * boost * genome.size.let { 0.97 + (it - 0.9) * 0.3 }
        return Stats(
            hp = (base.hp * m * v[0]).roundToLong().coerceAtLeast(1),
            atk = (base.atk * m * v[1]).roundToLong().coerceAtLeast(1),
            def = (base.def * m * v[2]).roundToLong().coerceAtLeast(1),
            spd = base.spd.toInt(),
            crit = base.crit + 0.01 * genome.rarity.ordinal,
            energyRegen = base.energyRegen + 0.02 * stars.coerceAtMost(10),
        )
    }

    fun power(s: Stats, b: Balance): Long =
        ((s.hp * b.stats.powerHp + s.atk * b.stats.powerAtk + s.def * b.stats.powerDef) * (1 + s.crit)).roundToLong()

    /** Coins to level from [from] up [n] levels: Σ levelCostPerLevel × (from + k). */
    fun levelCost(from: Int, n: Int, b: Balance): Long {
        // Arithmetic series, so it stays O(1) at any level.
        val first = from.toLong(); val last = from.toLong() + n - 1
        return b.economy.levelCostPerLevel * (first + last) * n / 2
    }

    fun ascendCost(stars: Int, b: Balance): Long {
        val s = stars.coerceAtLeast(1).toLong()
        return b.economy.ascendCostPerStar * s + b.economy.ascendCostQuadratic * (stars.toLong() * stars.toLong())
    }

    fun skillCost(level: Int, b: Balance): Pair<Long, Long> =
        b.economy.skillCoinPerLevel * level to b.economy.skillEssencePerLevel * level

    fun recycleValue(rarity: Rarity, stars: Int, level: Int, b: Balance): Long =
        b.economy.recycleValue[rarity.ordinal] + b.economy.recyclePerStar * stars + b.economy.recyclePerLevel * (level - 1)

    /** Account XP needed to go from level [level] to the next. Polynomial, so finite at any level. */
    fun playerXpToNext(level: Int, b: Balance): Long =
        (b.economy.playerXpBase * Math.pow(level.toDouble(), b.economy.playerXpExponent)).roundToLong().coerceAtLeast(1)

    /** Skin unlock star requirements: genome palette first, then the other three. */
    val SKIN_STARS = intArrayOf(0, 1, 3, 5)

    /** The palette index shown for skin slot [skin] of [genome]. */
    fun skinPalette(genome: Genome, skin: Int): Int {
        val order = listOf(genome.palette) + (0..3).filter { it != genome.palette }
        return order[skin.coerceIn(0, 3)]
    }
}
