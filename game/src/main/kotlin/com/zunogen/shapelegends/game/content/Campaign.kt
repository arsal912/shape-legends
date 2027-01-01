package com.zunogen.shapelegends.game.content

import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.balance.RewardSpec
import com.zunogen.shapelegends.game.model.Element
import com.zunogen.shapelegends.game.model.Rarity
import com.zunogen.shapelegends.game.procgen.SplitMix64
import kotlinx.serialization.Serializable
import kotlin.math.pow
import kotlin.math.roundToLong

/** Star objectives. The first goal of every stage is always [Win]. */
enum class GoalKind { Win, HpAbove, MaxTags, UnderTime, PerfectGuards, Combo, UseUltimate, NoKo }

@Serializable
data class Goal(val kind: GoalKind, val value: Int = 0) {
    val text: String
        get() = when (kind) {
            GoalKind.Win -> "Win the battle"
            GoalKind.HpAbove -> "Win with more than $value% team HP"
            GoalKind.MaxTags -> if (value == 0) "Win without tagging" else "Use $value tag${if (value == 1) "" else "s"} or fewer"
            GoalKind.UnderTime -> "Win in under $value seconds"
            GoalKind.PerfectGuards -> "Land $value Perfect Guard${if (value == 1) "" else "s"}"
            GoalKind.Combo -> "Reach a $value-hit combo"
            GoalKind.UseUltimate -> "Use your Ultimate"
            GoalKind.NoKo -> "Don't lose a fighter"
        }
}

/** What a finished battle reports, for star goals, quests and achievements. */
@Serializable
data class BattleStats(
    val won: Boolean,
    val draw: Boolean = false,
    val hpPercent: Int,
    val tags: Int,
    val seconds: Int,
    val perfectGuards: Int,
    val maxCombo: Int,
    val ultimates: Int,
    val fightersLost: Int,
    val kos: Int,
    val hits: Int = 0,
    val skillsUsed: Int = 0,
    val damageDealt: Long = 0,
    val enemyHpPercent: Int = 0,
    val timeUp: Boolean = false,
    val ultimateKos: Int = 0,
    val advantageHits: Int = 0,
    val tagStrikes: Int = 0,
    val bestHit: Long = 0,
)

object Goals {
    fun met(g: Goal, s: BattleStats): Boolean = s.won && when (g.kind) {
        GoalKind.Win -> true
        GoalKind.HpAbove -> s.hpPercent > g.value
        GoalKind.MaxTags -> s.tags <= g.value
        GoalKind.UnderTime -> s.seconds < g.value
        GoalKind.PerfectGuards -> s.perfectGuards >= g.value
        GoalKind.Combo -> s.maxCombo >= g.value
        GoalKind.UseUltimate -> s.ultimates >= 1
        GoalKind.NoKo -> s.fightersLost == 0
    }

    fun roll(r: SplitMix64, teamSize: Int): List<Goal> {
        val pool = mutableListOf(
            Goal(GoalKind.HpAbove, 50), Goal(GoalKind.UnderTime, 45), Goal(GoalKind.PerfectGuards, 2),
            Goal(GoalKind.Combo, 10), Goal(GoalKind.UseUltimate), Goal(GoalKind.NoKo),
        )
        if (teamSize > 1) pool += Goal(GoalKind.MaxTags, 1)
        val a = pool.removeAt(r.nextInt(pool.size))
        val b = pool.removeAt(r.nextInt(pool.size))
        return listOf(Goal(GoalKind.Win), a, b)
    }
}

@Serializable
data class StageSpec(
    val index: Long,
    val chapter: Long,
    val inChapter: Int,
    val boss: Boolean,
    val chapterName: String,
    val element: Element,
    val targetPower: Long,
    val enemies: List<EnemySpec>,
    val modifiers: List<Modifier>,
    val goals: List<Goal>,
    val reward: RewardSpec,
    val firstClear: RewardSpec,
    /** AI skill, 0 (easy) to 1 (hard). */
    val difficulty: Double,
    val timeOfDay: Int,
) {
    /** "3-7" style label (1-based). */
    val label: String get() = "${chapter + 1}-${inChapter + 1}"
}

object StageGenerator {
    const val VERSION = 1

    fun chapterOf(index: Long, b: Balance) = index / b.campaign.stagesPerChapter
    fun inChapter(index: Long, b: Balance) = (index % b.campaign.stagesPerChapter).toInt()

    /** P(n) = p0 × (1 + a·n)^k, with a sawtooth ramp inside each chapter and a boss bump. */
    fun targetPower(index: Long, b: Balance): Double {
        val c = b.campaign
        val i = inChapter(index, b)
        val boss = i == c.stagesPerChapter - 1
        val ramp = if (boss) c.bossMultiplier else c.rampStart + (c.rampEnd - c.rampStart) * i / (c.stagesPerChapter - 2).coerceAtLeast(1)
        return c.p0 * (1 + c.a * index).pow(c.k) * ramp
    }

    /** Enemy AI skill for a progress index (see CampaignBalance.aiStart). */
    fun difficulty(index: Long, b: Balance): Double {
        val c = b.campaign
        return c.aiStart + (c.aiMax - c.aiStart) * (1 - kotlin.math.exp(-index.toDouble().coerceAtLeast(0.0) / c.aiScale))
    }

    fun teamSize(index: Long, b: Balance): Int = when {
        index <= b.campaign.oneFighterUntil -> 1
        index <= b.campaign.twoFightersUntil -> 2
        else -> 3
    }

    fun reward(index: Long, b: Balance): RewardSpec {
        val c = b.campaign
        val g = 1 + c.rewardGrowth * index
        return RewardSpec(
            coins = (c.coinsBase * g.pow(c.coinsExponent)).roundToLong(),
            playerXp = (c.playerXpBase * g.pow(c.playerXpExponent)).roundToLong(),
            essence = (c.essenceBase + c.essencePerStage * index).roundToLong(),
            seasonXp = c.seasonXp,
        )
    }

    fun firstClear(index: Long, b: Balance): RewardSpec {
        val boss = inChapter(index, b) == b.campaign.stagesPerChapter - 1
        return RewardSpec(gems = if (boss) b.campaign.firstClearBossGems else b.campaign.firstClearGems, cores = b.campaign.firstClearCores)
    }

    fun generate(index: Long, salt: Long, b: Balance): StageSpec {
        val c = b.campaign
        val chapter = chapterOf(index, b)
        val inCh = inChapter(index, b)
        val boss = inCh == c.stagesPerChapter - 1
        val r = SplitMix64(SplitMix64.seedFor(salt, "stage", index, VERSION))
        val element = Biomes.chapterElement(chapter, salt)
        val target = targetPower(index, b)
        val size = teamSize(index, b)
        val bossRarity = if (chapter >= 9) Rarity.Mythic else Rarity.Legendary
        val enemies = EnemyBuilder.team(r.nextLong(), target, size, b, element, c.elementBias, index, bossLeader = boss, bossRarity = bossRarity)
        val modCount = when {
            chapter < c.modifiersFromChapter - 1 -> 0
            chapter < 12 -> r.nextInt(2)
            else -> 1 + r.nextInt(2)
        }
        val mods = Modifiers.roll(modCount, Modifiers.CAMPAIGN_POOL, { r.nextInt(it) }, { element })
        val diff = difficulty(index, b) + if (boss) c.aiBossBonus else 0.0
        return StageSpec(
            index = index, chapter = chapter, inChapter = inCh, boss = boss,
            chapterName = Biomes.chapterName(chapter, salt), element = element,
            targetPower = target.roundToLong(), enemies = enemies, modifiers = mods,
            goals = Goals.roll(r, size), reward = reward(index, b), firstClear = firstClear(index, b),
            difficulty = diff.coerceAtMost(1.0), timeOfDay = r.nextInt(3),
        )
    }

    /** Stars in a chapter's chest thresholds and their rewards. */
    fun chestReward(chapter: Long, threshold: Int, b: Balance): RewardSpec {
        val g = 1 + chapter
        return when (threshold) {
            b.campaign.chapterChestStars[0] -> RewardSpec(coins = 500L * g, cores = 1)
            b.campaign.chapterChestStars[1] -> RewardSpec(coins = 900L * g, gems = 20, essence = 40L * g)
            else -> RewardSpec(gems = 60, cores = 2, essence = 80L * g)
        }
    }
}
