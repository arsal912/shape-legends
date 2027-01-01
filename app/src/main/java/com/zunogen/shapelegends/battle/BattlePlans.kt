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
import com.zunogen.shapelegends.game.content.ArenaGenerator
import com.zunogen.shapelegends.game.content.ArenaOpponent
import com.zunogen.shapelegends.game.content.ChallengeGenerator
import com.zunogen.shapelegends.game.content.ChallengeKind
import com.zunogen.shapelegends.game.content.ChallengeSpec
import com.zunogen.shapelegends.game.content.TowerFloorSpec
import com.zunogen.shapelegends.game.content.TowerGenerator
import com.zunogen.shapelegends.game.save.ArenaLogic
import com.zunogen.shapelegends.game.save.ChallengeLogic
import com.zunogen.shapelegends.game.util.localDay
import com.zunogen.shapelegends.game.util.weekKey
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
    val tower: TowerFloorSpec? = null,
    val arena: ArenaOpponent? = null,
    val challenge: ChallengeSpec? = null,
) {
    val isTutorial get() = mode == Modes.TUTORIAL
    val isTraining get() = mode == Modes.TRAINING
    /** Modes whose battles are recorded and rewarded. */
    val counts get() = !isTutorial && !isTraining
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
                val boosted = ("boost:$idx" in s.flags && (s.campaign.losses[idx] ?: 0) >= b.campaign.boostAfterLosses) ||
                    com.zunogen.shapelegends.game.save.GameLogic.BOOST_ACTIVE in s.flags
                val first = idx >= s.campaign.next
                BattlePlan(
                    mode, key,
                    BattleSetup(seed, team(s, if (boosted) b.campaign.boostMultiplier else 1.0), spec.enemies.map(::enemy), spec.modifiers, spec.difficulty, b.engine.roundSeconds),
                    Biomes.of(spec.element, spec.timeOfDay), "Stage ${spec.label}", spec.chapterName, spec.goals, spec.reward,
                    if (first) spec.firstClear else null, null, spec.modifiers, spec.enemies.map { it.level }, spec,
                )
            }
            Modes.TOWER -> {
                val floor = key.toLong()
                // Floors are climbed in order and pay once; anything else is refused.
                check(floor == s.tower.next) { "floor $floor is not the next floor (${s.tower.next})" }
                val spec = TowerGenerator.generate(floor, s.installSalt, b)
                BattlePlan(
                    mode, key,
                    BattleSetup(seed, team(s), spec.enemies.map(::enemy), spec.modifiers, spec.difficulty, b.engine.roundSeconds),
                    Biomes.of(spec.element, spec.timeOfDay), "Floor $floor", listOfNotNull("Endless Tower", spec.tag?.lowercase()?.replaceFirstChar { it.uppercase() }).joinToString(" · "),
                    listOf(Goal(GoalKind.Win)), spec.reward, if (floor == s.tower.next) spec.milestone else null, null, spec.modifiers,
                    spec.enemies.map { it.level }, tower = spec,
                )
            }
            Modes.ARENA -> {
                val day = app.time.localDay()
                val opp = ArenaLogic.opponents(s, day, b)[key.toInt().coerceIn(0, 2)]
                BattlePlan(
                    mode, key,
                    BattleSetup(seed, team(s), opp.team.map(::enemy), emptyList(), ArenaGenerator.difficulty(opp.rating, b), b.engine.roundSeconds),
                    Biomes.of(opp.leader.element, (opp.rating / 7) % 3), "Arena", "vs ${opp.name} · ${opp.rating}",
                    listOf(Goal(GoalKind.Win)), ArenaLogic.winReward(s.arena.rating, b), null, null, emptyList(),
                    opp.team.map { it.level }, arena = opp,
                )
            }
            Modes.CHALLENGE -> {
                val day = app.time.localDay(); val week = app.time.weekKey()
                val c = checkNotNull(ChallengeGenerator.byId(key, day, week, s.installSalt, b, s.campaign.next)) { "challenge $key has ended" }
                val step = if (c.kind == ChallengeKind.Weekly) ChallengeLogic.weeklyStep(s, c.id).coerceAtMost(c.steps - 1) else 0
                val enemies = ChallengeGenerator.enemies(c, step, s.installSalt, b, s.campaign.next)
                val sub = when (c.kind) {
                    ChallengeKind.Daily -> "Daily challenge"
                    ChallengeKind.Weekly -> "Weekly · boss ${step + 1} of ${c.steps}"
                    ChallengeKind.Trial -> "Trial"
                }
                BattlePlan(
                    mode, key,
                    BattleSetup(seed, team(s), enemies.map(::enemy), c.modifiers, ChallengeGenerator.difficulty(c, s.campaign.next, b), b.engine.roundSeconds),
                    Biomes.of(c.element, (day % 3).toInt()), c.name, sub, listOf(Goal(GoalKind.Win)), ChallengeLogic.rewardFor(s, c), null, null, c.modifiers,
                    enemies.map { it.level }, challenge = c,
                )
            }
            Modes.TRAINING -> training(s, seed)
            else -> error("unknown mode $mode")
        }
    }

    /** S66: your team against a dummy that never goes down; no timer, no rewards, nothing recorded. */
    private fun training(s: SaveState, seed: Long): BattlePlan {
        val dummy = GenomeGenerator.generate(777, Element.Earth, ShapeClass.Guardian, Rarity.Common)
        val level = s.teamShapes.maxOfOrNull { it.level } ?: 1
        return BattlePlan(
            Modes.TRAINING, "0",
            BattleSetup(seed, team(s), listOf(FighterSetup(dummy, level, 0, listOf(1, 1, 1, 1))), emptyList(), 0.35, 0, training = true),
            Biomes.of(Element.Air, 0), "Training", "Training Grounds", emptyList(), RewardSpec(), null, null, emptyList(), listOf(level),
        )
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
