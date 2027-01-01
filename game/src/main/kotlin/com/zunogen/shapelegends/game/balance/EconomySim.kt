package com.zunogen.shapelegends.game.balance

import com.zunogen.shapelegends.game.content.EnemySpec
import com.zunogen.shapelegends.game.content.StageGenerator
import com.zunogen.shapelegends.game.engine.Battle
import com.zunogen.shapelegends.game.engine.BattleSetup
import com.zunogen.shapelegends.game.engine.FighterSetup
import com.zunogen.shapelegends.game.engine.Outcome
import com.zunogen.shapelegends.game.model.Formulas
import com.zunogen.shapelegends.game.save.Achievements
import com.zunogen.shapelegends.game.save.DailyLogin
import com.zunogen.shapelegends.game.save.Inbox
import com.zunogen.shapelegends.game.save.Items
import com.zunogen.shapelegends.game.save.Quests
import com.zunogen.shapelegends.game.save.SeasonLogic
import com.zunogen.shapelegends.game.save.Shop
import com.zunogen.shapelegends.game.save.GameLogic
import com.zunogen.shapelegends.game.save.OpResult
import com.zunogen.shapelegends.game.save.OwnedShape
import com.zunogen.shapelegends.game.save.Results
import com.zunogen.shapelegends.game.save.SaveState
import com.zunogen.shapelegends.game.save.ShapeOps

/**
 * Economy simulator (spec §12). A bot plays the campaign with the game's own rules: real
 * headless AI-vs-AI battles at "average player" skill, real rewards, and simple spending habits
 * (level the team, ascend at the cap, forge with Cores, recycle spares, use the free Boost after
 * losses). It reports where the player would get stuck and how resources build up.
 */
object EconomySim {
    data class Config(
        val stages: Long = 2000,
        val seed: Long = 20270101,
        val playerSkill: Double = 0.5,
        val battlesPerDay: Int = 25,
        /** More attempts than this on one stage counts as a wall. */
        val maxAttempts: Int = 20,
        val keepShapes: Int = 6,
    )

    data class Row(
        val stage: Long, val attempts: Int, val day: Long, val playerPower: Long, val targetPower: Long,
        val coins: Long, val gems: Long, val essence: Long, val cores: Long, val shapes: Int, val teamLevel: Int, val teamStars: Int,
    ) {
        val ratio: Double get() = playerPower.toDouble() / targetPower.coerceAtLeast(1)
    }

    data class Report(val config: Config, val rows: List<Row>, val walls: List<Row>, val battles: Long, val days: Long) {
        val maxAttempts: Int get() = rows.maxOfOrNull { it.attempts } ?: 0
        val minRatio: Double get() = rows.minOfOrNull { it.ratio } ?: 0.0
        val maxRatio: Double get() = rows.maxOfOrNull { it.ratio } ?: 0.0
    }

    fun run(cfg: Config, b: Balance, progress: (Row) -> Unit = {}): Report {
        val epoch = b.season.epochDay
        var now = 0L
        var s = GameLogic.newGame(cfg.seed, now, b)
        s = GameLogic.chooseStarter(s, 0, now)
        s = GameLogic.setName(s, "Bot")
        s = GameLogic.finishTutorial(s, false)
        s = GameLogic.tutorialRewards(s, now, b)
        var day = epoch
        var battlesToday = 0
        var battles = 0L
        var dayStarted = -1L
        val rows = ArrayList<Row>()
        val walls = ArrayList<Row>()

        fun week() = day - Math.floorMod(day - epoch, 7L)
        fun newDayIfNeeded() {
            if (dayStarted == day) return
            dayStarted = day
            s = DailyLogin.claim(s, day, DailyLogin.cycleStart(day, epoch), b)
            (ShapeOps.forge(s, 1, true, day, week(), now, b) as? OpResult.Ok)?.let { s = it.state }
        }
        fun tick() {
            battles++; battlesToday++; now += 90_000
            if (battlesToday >= cfg.battlesPerDay) {
                s = collect(s, b, day, week(), now)
                battlesToday = 0; day++; now = (day - epoch) * 86_400_000L
            }
        }

        while (s.campaign.next < cfg.stages) {
            val idx = s.campaign.next
            val spec = StageGenerator.generate(idx, s.installSalt, b)
            var attempts = 0
            var won = false
            while (!won) {
                newDayIfNeeded()
                s = spend(s, b, cfg, day, week(), now)
                s = GameLogic.setTeam(s, GameLogic.autoTeam(s, spec.enemies.map { it.genome.element }, b))
                val boosted = (s.campaign.losses[idx] ?: 0) >= b.campaign.boostAfterLosses
                val boost = if (boosted) b.campaign.boostMultiplier else 1.0
                val team = s.teamShapes.map { FighterSetup(it.genome, it.level, it.stars, it.skillLevels, statBoost = boost) }
                val enemies = spec.enemies.map { FighterSetup(it.genome, it.level, it.stars, List(4) { _ -> it.skillLevel }, boss = it.boss, statBoost = if (it.boss) EnemySpec.BOSS_STAT else 1.0) }
                val battle = Battle(BattleSetup(cfg.seed * 7919 + battles, team, enemies, spec.modifiers, spec.difficulty, b.engine.roundSeconds, playerAi = cfg.playerSkill), b)
                while (!battle.finished) battle.step(null)
                val st = battle.stats()
                attempts++
                won = battle.outcome == Outcome.Win
                val stars = Results.stars(spec.goals, st).count { it }
                s = Results.finishBattle(
                    s, b, "campaign", idx.toString(), battles + 1, st, spec.goals, spec.reward, if (idx >= s.campaign.next) spec.firstClear else null, null, day, week(),
                    onWin = { Results.campaignWin(it, idx, stars, spec.boss, day, week()) },
                    onLoss = { Results.campaignLoss(it, idx) },
                )
                tick()
                if (!won && attempts >= cfg.maxAttempts) {
                    walls += row(s, idx, attempts, day, spec.targetPower, b)
                    // Record the wall, then let the bot through so the rest of the curve is still measured.
                    s = Results.campaignWin(s, idx, 1, spec.boss)
                    won = true
                }
                if (!won && idx > 0) {
                    // Grind one battle on the previous stage for Coins, like a player would.
                    val prev = StageGenerator.generate(idx - 1, s.installSalt, b)
                    s = GameLogic.grant(s, prev.reward, b)
                    tick()
                }
            }
            val r = row(s, idx, attempts, day, spec.targetPower, b)
            rows += r
            progress(r)
        }
        return Report(cfg, rows, walls, battles, day - epoch + 1)
    }

    private fun row(s: SaveState, idx: Long, attempts: Int, day: Long, target: Long, b: Balance): Row {
        val team = s.teamShapes
        return Row(
            idx, attempts, day, s.teamPower(b), target, s.wallet.coins, s.wallet.gems, s.wallet.essence, s.wallet.cores,
            s.shapes.size, team.maxOfOrNull { it.level } ?: 0, team.maxOfOrNull { it.stars } ?: 0,
        )
    }

    /** End of a play day: everything a player taps "Claim" on (quests, achievements, season, inbox, chests). */
    private fun collect(s0: SaveState, b: Balance, day: Long, week: Long, now: Long): SaveState {
        var s = s0
        Quests.daily(s, day, b).forEach { s = Quests.claim(s, it, false, day, week, b) }
        Quests.weekly(s, week, b).forEach { s = Quests.claim(s, it, true, day, week, b) }
        Quests.CHESTS.forEach { s = Quests.claimChest(s, it, day, b) }
        repeat(3) { Achievements.ALL.forEach { a -> if (Achievements.ready(s, a, b)) s = Achievements.claim(s, a, b) } }
        s = SeasonLogic.sync(s, day, now, b)
        s = SeasonLogic.claimAllMissions(SeasonLogic.claimAllPass(s, b), day, b)
        s = Inbox.claimAll(s, b)
        Shop.takeFreeChest(s, now, b)?.let { s = it }
        for (kind in Items.ChestKind.entries) {
            while (s.item(kind.key) > 0 && s.shapes.size < s.slots) s = Items.openChest(s, kind, now, b)?.first ?: break
        }
        return s
    }

    /** The bot's spending habits, in priority order. */
    private fun spend(s0: SaveState, b: Balance, cfg: Config, day: Long, week: Long, now: Long): SaveState {
        var s = s0
        fun apply(r: OpResult) { if (r is OpResult.Ok) s = r.state }
        // Spare Gems (above a small reserve) become Forge Cores, like most players would do.
        if (s.campaign.next >= b.features.forge) {
            while (s.wallet.gems >= b.economy.gemsToCoresGems + 300) apply(com.zunogen.shapelegends.game.save.Shop.exchange(s, com.zunogen.shapelegends.game.save.Shop.Exchange.Cores, b))
        }
        // Forge with Cores once the Forge is open.
        if (s.campaign.next >= b.features.forge) {
            while (s.wallet.cores >= b.economy.forgeTenCoreCost && s.shapes.size + 10 <= s.slots) apply(ShapeOps.forge(s, 10, false, day, week, now, b))
            while (s.wallet.cores >= b.economy.forgeCoreCost && s.shapes.size < s.slots) apply(ShapeOps.forge(s, 1, false, day, week, now, b))
        }
        // Keep the strongest few; recycle the rest for Essence.
        val keep = s.shapes.sortedByDescending { it.power(b) }.take(cfg.keepShapes).map { it.id }.toSet() + s.team
        val spare = s.shapes.filter { it.id !in keep && ShapeOps.recyclable(s, it) }.map { it.id }
        if (spare.isNotEmpty()) apply(ShapeOps.recycle(s, spare, b))
        val team = s.shapes.sortedByDescending { it.power(b) }.take(3).map { it.id }
        // Ascend when a team member sits at its level cap.
        for (id in team) {
            val sh = s.shape(id) ?: continue
            if (sh.level >= Formulas.levelCap(sh.stars, b)) apply(ShapeOps.ascend(s, id, b))
        }
        // Level the weakest team member first, in small steps, while Coins last.
        var guard = 0
        while (guard++ < 200) {
            val target = team.mapNotNull { s.shape(it) }.filter { it.level < Formulas.levelCap(it.stars, b) }.minByOrNull { it.power(b) } ?: break
            val n = minOf(ShapeOps.affordableLevels(target, s.wallet.coins, b), 5)
            if (n <= 0) break
            val before = s
            apply(ShapeOps.levelUp(s, target.id, n, b, day, week))
            if (s === before) break
        }
        // Spare Essence goes into skills of the leader.
        team.firstOrNull()?.let { id -> repeat(2) { slot -> apply(ShapeOps.upgradeSkill(s, id, slot, b, day, week)) } }
        return s
    }

    fun OwnedShape.short(b: Balance) = "Lv$level★$stars ${genome.rarity.label} ${power(b)}"
}

/** CLI: `./gradlew :game:economySim` (optional args: stages, battlesPerDay). Prints the curve and any walls. */
fun main(args: Array<String>) {
    val b = Balance()
    val cfg = EconomySim.Config(stages = args.getOrNull(0)?.toLongOrNull() ?: 2000, battlesPerDay = args.getOrNull(1)?.toIntOrNull() ?: 25)
    val t0 = System.nanoTime()
    val report = EconomySim.run(cfg, b) { r ->
        if (r.stage % 100 == 99L || r.stage < 10) println(
            "stage %5d  day %4d  tries %2d  power %,12d / target %,12d  (x%.2f)  coins %,12d  gems %,7d  ess %,9d  cores %3d  shapes %3d  lv %4d ★%3d"
                .format(r.stage + 1, r.day - b.season.epochDay + 1, r.attempts, r.playerPower, r.targetPower, r.ratio, r.coins, r.gems, r.essence, r.cores, r.shapes, r.teamLevel, r.teamStars),
        )
    }
    println()
    println("stages ${report.rows.size}, battles ${report.battles}, days ${report.days}, max tries ${report.maxAttempts}, power/target x%.2f..x%.2f, walls ${report.walls.size}, %.1fs"
        .format(report.minRatio, report.maxRatio, (System.nanoTime() - t0) / 1e9))
    report.walls.take(20).forEach { println("WALL at stage ${it.stage + 1}: ${it.attempts} tries, power ${it.playerPower} vs ${it.targetPower}") }
}
