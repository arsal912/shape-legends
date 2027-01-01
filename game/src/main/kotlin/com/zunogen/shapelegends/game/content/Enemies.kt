package com.zunogen.shapelegends.game.content

import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.model.Element
import com.zunogen.shapelegends.game.model.Formulas
import com.zunogen.shapelegends.game.model.Rarity
import com.zunogen.shapelegends.game.model.ShapeClass
import com.zunogen.shapelegends.game.procgen.Genome
import com.zunogen.shapelegends.game.procgen.GenomeGenerator
import com.zunogen.shapelegends.game.procgen.SplitMix64
import kotlinx.serialization.Serializable
import kotlin.math.ceil
import kotlin.math.max

/** One generated opponent. */
@Serializable
data class EnemySpec(val genome: Genome, val level: Int, val stars: Int, val skillLevel: Int, val boss: Boolean = false) {
    fun power(b: Balance): Long = Formulas.stats(genome, level, stars, b, if (boss) BOSS_STAT else 1.0).power(b)

    companion object {
        /** Bosses are drawn larger and hit a little harder than their level shows. */
        const val BOSS_STAT = 1.08
        const val MAX_LEVEL = 1_000_000_000
        const val MAX_STARS = 100_000_000
    }
}

object EnemyBuilder {
    /** Highest rarity regular enemies can roll, by progress index. */
    fun maxRarity(progress: Long): Int = (1 + progress / 15).coerceAtMost(4).toInt()

    /**
     * Builds a team of [count] Shapes whose total power is close to [target]. Level and stars are
     * solved from the genome's level-1 power, so the result is valid at any progress index.
     */
    fun team(
        seed: Long, target: Double, count: Int, b: Balance, biome: Element?, bias: Double, progress: Long,
        bossLeader: Boolean = false, bossRarity: Rarity = Rarity.Legendary, forceRarity: Rarity? = null,
    ): List<EnemySpec> {
        val r = SplitMix64(seed)
        val weights = DoubleArray(count) { 0.92 + 0.16 * r.nextDouble() }
        val wsum = weights.sum()
        val maxRank = maxRarity(progress)
        return List(count) { i ->
            val gseed = r.nextSeed32()
            val boss = bossLeader && i == 0
            val element = if (biome != null && r.nextDouble() < bias) biome else null
            var g = if (boss) GenomeGenerator.generate(gseed, biome, ShapeClass.Guardian, bossRarity)
            else GenomeGenerator.generate(gseed, element, null, forceRarity)
            if (!boss && forceRarity == null && g.rarity.ordinal > maxRank) g = GenomeGenerator.generate(gseed, element ?: g.element, g.shapeClass, Rarity.entries[maxRank])
            val share = target * weights[i] / wsum
            solve(g, share, b, boss)
        }
    }

    /** Smallest star count whose level cap reaches [share] power, then the level that hits it. */
    fun solve(g: Genome, share: Double, b: Balance, boss: Boolean): EnemySpec {
        val boost = if (boss) EnemySpec.BOSS_STAT else 1.0
        val p1 = Formulas.stats(g, 1, 0, b, boost).power(b).toDouble().coerceAtLeast(1.0)
        val m = share / p1
        val gr = b.stats.growth
        val sb = b.stats.starBonus
        fun levelFor(s: Long): Double = 1 + (m / (1 + sb * s) - 1) / gr
        fun cap(s: Long): Double = b.stats.levelCapBase + b.stats.levelCapPerStar * s.toDouble()
        var lo = 0L
        var hi = EnemySpec.MAX_STARS.toLong()
        if (levelFor(0) <= cap(0)) hi = 0
        while (lo < hi) {
            val mid = (lo + hi) / 2
            if (levelFor(mid) <= cap(mid)) hi = mid else lo = mid + 1
        }
        val stars = lo.toInt()
        val level = ceil(levelFor(lo)).coerceIn(1.0, cap(lo)).coerceAtMost(EnemySpec.MAX_LEVEL.toDouble()).toInt()
        // About what a player keeps their skills at: one level per 25 Shape levels, within the star cap.
        val skill = max(1, minOf(Formulas.skillCap(stars, b), 1 + level / 25))
        return EnemySpec(g, level, stars, skill, boss)
    }
}
