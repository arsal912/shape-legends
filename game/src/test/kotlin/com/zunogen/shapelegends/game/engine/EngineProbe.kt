package com.zunogen.shapelegends.game.engine

import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.content.StageGenerator
import com.zunogen.shapelegends.game.save.Starters
import org.junit.Test

class EngineProbe {
    @Test
    fun probe() {
        val b = Balance()
        for (stage in listOf(0L, 5L, 9L, 25L, 60L)) {
            var wins = 0; var total = 0; var ticks = 0L; var draws = 0
            for (seed in 0 until 60) {
                val spec = StageGenerator.generate(stage, 42, b)
                // Player: starter team levelled to roughly match the target.
                val starter = Starters.ALL[seed % 3].genome
                val size = spec.enemies.size
                val ally = (0 until size).map { i -> com.zunogen.shapelegends.game.procgen.GenomeGenerator.generate(1000L + seed * 7 + i) }
                val genomes = listOf(starter) + ally.drop(1)
                val per = spec.targetPower.toDouble() / size
                val team = genomes.take(size).map { g ->
                    val e = com.zunogen.shapelegends.game.content.EnemyBuilder.solve(g, per, b, false)
                    FighterSetup(g, e.level, e.stars, listOf(e.skillLevel, e.skillLevel, e.skillLevel, e.skillLevel))
                }
                val enemies = spec.enemies.map { FighterSetup(it.genome, it.level, it.stars, List(4) { _ -> it.skillLevel }, boss = it.boss, statBoost = if (it.boss) EnemySpecBoost else 1.0) }
                val battle = Battle(BattleSetup(seed.toLong(), team, enemies, spec.modifiers, spec.difficulty, playerAi = 0.5), b)
                while (!battle.finished && battle.tick < 100_000) battle.step(null)
                total++; ticks += battle.tick
                if (battle.outcome == Outcome.Win) wins++
                if (battle.outcome == Outcome.Draw) draws++
            }
            println("stage $stage: win ${wins * 100 / total}% draws $draws avg ${ticks / total / 60}s")
        }
    }

    companion object { const val EnemySpecBoost = 1.08 }
}
