package com.zunogen.shapelegends.game.engine

import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.content.EnemySpec
import com.zunogen.shapelegends.game.content.Modifier
import com.zunogen.shapelegends.game.content.ModifierKind
import com.zunogen.shapelegends.game.content.StageGenerator
import com.zunogen.shapelegends.game.model.Element
import com.zunogen.shapelegends.game.procgen.GenomeGenerator
import com.zunogen.shapelegends.game.procgen.SplitMix64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineTest {
    private val b = Balance()

    private fun team(seed: Long, level: Int, n: Int = 3) = (0 until n).map { i ->
        FighterSetup(GenomeGenerator.generate(seed * 10 + i), level, 1, listOf(2, 2, 2, 2))
    }

    private fun aiBattle(seed: Long, mods: List<Modifier> = emptyList(), limit: Int = 90): Battle {
        val battle = Battle(BattleSetup(seed, team(seed, 20), team(seed + 7, 20), mods, 0.5, limit, playerAi = 0.5), b)
        while (!battle.finished && battle.tick < 200_000) battle.step(null)
        return battle
    }

    @Test
    fun sameSeedSameBattle() {
        for (seed in listOf(1L, 42L, 987_654_321L)) {
            val a = aiBattle(seed)
            val c = aiBattle(seed)
            assertTrue(a.finished)
            assertEquals(a.stateHash(), c.stateHash())
            assertEquals(a.outcome, c.outcome)
            assertEquals(a.stats(), c.stats())
        }
        assertNotEquals(aiBattle(1).stateHash(), aiBattle(2).stateHash())
    }

    @Test
    fun scriptedPlayerInputsAreDeterministic() {
        fun run(): Long {
            val battle = Battle(BattleSetup(99, team(3, 15), team(4, 15), emptyList(), 0.6, 90), b)
            val r = SplitMix64(1234)
            val input = Input()
            while (!battle.finished && battle.tick < 60 * 90 + 10) {
                input.clear()
                input.moveX = r.nextInt(3) - 1
                input.attack = r.nextInt(4) == 0
                input.guard = r.nextInt(9) == 0
                input.jump = r.nextInt(40) == 0
                input.skill1 = r.nextInt(120) == 0
                input.ult = r.nextInt(200) == 0
                battle.step(input)
            }
            return battle.stateHash()
        }
        assertEquals(run(), run())
    }

    @Test
    fun headlessRunsFarFasterThanRealTime() {
        var ticks = 0L
        val t0 = System.nanoTime()
        for (seed in 0L until 60L) ticks += aiBattle(seed).tick
        val seconds = (System.nanoTime() - t0) / 1e9
        val realSeconds = ticks / b.engine.ticksPerSecond.toDouble()
        val speedup = realSeconds / seconds
        println("headless: ${ticks} ticks in %.2fs = %.0fx real time".format(seconds, speedup))
        assertTrue("headless speed ${speedup.toInt()}x is below 1000x", speedup > 1000)
    }

    @Test
    fun everyModifierRunsToAnEnd() {
        for (k in ModifierKind.entries) {
            val battle = aiBattle(5, listOf(Modifier(k, if (k == ModifierKind.ElementalStorm) Element.Fire else null)))
            assertTrue("$k finished", battle.finished)
            val st = battle.stats()
            assertTrue("$k HP% in range", st.hpPercent in 0..100 && st.enemyHpPercent in 0..100)
        }
    }

    @Test
    fun timeLimitEndsTheBattle() {
        // Two dummies that never act: the timer decides.
        val setup = BattleSetup(8, team(1, 10, 1), team(2, 10, 1), emptyList(), 0.0, 5, dummy = true)
        val battle = Battle(setup, b)
        while (!battle.finished && battle.tick < 10_000) battle.step(Input())
        assertTrue(battle.finished)
        assertTrue(battle.stats().timeUp)
        assertEquals(5 * b.engine.ticksPerSecond, battle.tick)
    }

    @Test
    fun trainingNeverEndsAndResetsOnRequest() {
        val battle = Battle(BattleSetup(3, team(1, 30), team(2, 1, 1), emptyList(), 0.5, 0, training = true), b)
        battle.trainer.dummy = DummyMode.FightBack
        val input = Input()
        repeat(60 * 120) {
            input.clear(); input.attack = it % 7 == 0; input.moveX = 1
            battle.step(input)
        }
        assertFalse(battle.finished)
        assertTrue(battle.sides.all { s -> s.fighters.all { it.alive } })
        assertEquals(100.0, battle.sides[0].f.energy, 0.0)
        battle.trainer.resetRequested = true
        battle.step(Input())
        assertEquals(battle.sides[1].f.maxHp, battle.sides[1].f.hp, 1e-9)
    }

    @Test
    fun strongerTeamUsuallyWins() {
        var wins = 0
        for (seed in 0L until 30L) {
            val battle = Battle(BattleSetup(seed, team(seed, 40), team(seed + 3, 10), emptyList(), 0.5, 90, playerAi = 0.5), b)
            while (!battle.finished) battle.step(null)
            if (battle.outcome == Outcome.Win) wins++
        }
        assertTrue("stronger team won $wins/30", wins >= 27)
    }

    @Test
    fun stagesStayPlayableAtExtremeIndices() {
        for (i in listOf(0L, 1L, 999_999L, 1_000_000L, 1_000_000_000L, Long.MAX_VALUE / 2)) {
            val spec = StageGenerator.generate(i, 77, b)
            val enemies = spec.enemies.map { FighterSetup(it.genome, it.level, it.stars, List(4) { _ -> it.skillLevel }, boss = it.boss, statBoost = if (it.boss) EnemySpec.BOSS_STAT else 1.0) }
            val battle = Battle(BattleSetup(i, enemies, enemies, spec.modifiers, spec.difficulty, 90, playerAi = 0.5), b)
            repeat(600) { if (!battle.finished) battle.step(null) }
            battle.sides.forEach { s -> s.fighters.forEach { f -> assertTrue("finite HP at $i", f.hp.isFinite() && f.maxHp.isFinite()) } }
        }
    }
}
