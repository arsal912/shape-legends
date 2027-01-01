package com.zunogen.shapelegends.battle

import com.zunogen.shapelegends.AppContainer
import com.zunogen.shapelegends.game.balance.RewardSpec
import com.zunogen.shapelegends.game.content.Biome
import com.zunogen.shapelegends.game.content.Biomes
import com.zunogen.shapelegends.game.content.EnemySpec
import com.zunogen.shapelegends.game.content.Goal
import com.zunogen.shapelegends.game.content.GoalKind
import com.zunogen.shapelegends.game.content.Modifier
import com.zunogen.shapelegends.game.content.StageGenerator
import com.zunogen.shapelegends.game.content.StageSpec
import com.zunogen.shapelegends.game.engine.BattleSetup
import com.zunogen.shapelegends.game.engine.FighterSetup
import com.zunogen.shapelegends.game.model.Element
import com.zunogen.shapelegends.game.model.Rarity
import com.zunogen.shapelegends.game.model.ShapeClass
import com.zunogen.shapelegends.game.procgen.GenomeGenerator
import com.zunogen.shapelegends.game.procgen.SplitMix64
import com.zunogen.shapelegends.game.save.OwnedShape
import com.zunogen.shapelegends.game.save.SaveState

/** Everything needed to run and score one battle. */
class BattlePlan(
    val mode: String,
    val key: String,
    val setup: BattleSetup,
    val biome: Biome,
    val title: String,
    val subtitle: String,
    val goals: List<Goal>,
    val reward: RewardSpec,
    val firstClear: RewardSpec?,
    val featured: Element?,
    val modifiers: List<Modifier>,
    val enemyLevels: List<Int>,
    val stage: StageSpec? = null,
) {
    val isTutorial get() = mode == Modes.TUTORIAL
}

object Modes {
    const val CAMPAIGN = "campaign"
    const val TUTORIAL = "tutorial"
    const val TOWER = "tower"
    const val ARENA = "arena"
    const val CHALLENGE = "challenge"
    const val TRAINING = "training"
}

object BattlePlans {
    fun fighter(s: OwnedShape, boost: Double = 1.0) = FighterSetup(s.genome, s.level, s.stars, s.skillLevels, s.skin, statBoost = boost, shapeId = s.id)

    fun enemy(e: EnemySpec) = FighterSetup(e.genome, e.level, e.stars, List(4) { e.skillLevel }, boss = e.boss, statBoost = if (e.boss) EnemySpec.BOSS_STAT else 1.0)

    fun team(s: SaveState, boost: Double = 1.0): List<FighterSetup> =
        (s.teamShapes.ifEmpty { listOfNotNull(s.leader) }).map { fighter(it, boost) }

    fun build(app: AppContainer, s: SaveState, mode: String, key: String, seed: Long): BattlePlan {
        val b = app.balance
        return when (mode) {
            Modes.TUTORIAL -> tutorial(s, seed)
            Modes.CAMPAIGN -> {
                val idx = key.toLong()
                val spec = StageGenerator.generate(idx, s.installSalt, b)
                val boosted = "boost:$idx" in s.flags && (s.campaign.losses[idx] ?: 0) >= b.campaign.boostAfterLosses
                val first = idx >= s.campaign.next
                BattlePlan(
                    mode, key,
                    BattleSetup(seed, team(s, if (boosted) b.campaign.boostMultiplier else 1.0), spec.enemies.map(::enemy), spec.modifiers, spec.difficulty, b.engine.roundSeconds),
                    Biomes.of(spec.element, spec.timeOfDay), "Stage ${spec.label}", spec.chapterName, spec.goals, spec.reward,
                    if (first) spec.firstClear else null, null, spec.modifiers, spec.enemies.map { it.level }, spec,
                )
            }
            else -> error("unknown mode $mode")
        }
    }

    /** The FTUE battle (S06): the three starters against a Training Dummy that never fights back. */
    private fun tutorial(s: SaveState, seed: Long): BattlePlan {
        val dummy = GenomeGenerator.generate(777, Element.Earth, ShapeClass.Guardian, Rarity.Common)
        val leader = s.leader
        val mine = buildList {
            if (leader != null) add(fighter(leader))
            com.zunogen.shapelegends.game.save.Starters.ALL.filter { st -> st.seed != leader?.genome?.seed }.forEach { add(FighterSetup(it.genome, 1, 0, listOf(1, 1, 1, 1))) }
        }.take(3)
        return BattlePlan(
            Modes.TUTORIAL, "0",
            BattleSetup(seed, mine, listOf(FighterSetup(dummy, 1, 0, listOf(1, 1, 1, 1))), emptyList(), 0.0, 0, scripted = true, dummy = true),
            Biomes.of(Element.Air, 0), "Tutorial", "Training Grounds", listOf(Goal(GoalKind.Win)), RewardSpec(), null, null, emptyList(), listOf(1),
        )
    }

    fun newSeed(s: SaveState, battleId: Long): Long = SplitMix64.seedFor(s.installSalt, "battle", battleId, 1)
}
