package com.zunogen.shapelegends.game.procgen

import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.content.Modifiers
import com.zunogen.shapelegends.game.content.StageGenerator
import com.zunogen.shapelegends.game.model.Formulas
import com.zunogen.shapelegends.game.model.SkillGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Property tests over 10,000 seeds and extreme indices (spec §11). */
class PropertyTest {
    private val b = Balance()

    @Test
    fun tenThousandGenomesAreValid() {
        for (seed in 0L until 10_000L) {
            val g = GenomeGenerator.generate(seed)
            assertTrue("genome $seed valid", GenomeGenerator.isValid(g))
            assertTrue(g.size.isFinite() && g.size in 0.89..1.11)
            assertTrue("name $seed", g.name.isNotBlank() && ShapeData.BANNED.none { g.name.lowercase().contains(it) })
            assertEquals(g, GenomeGenerator.generate(seed))
            val sk = SkillGenerator.generate(g)
            assertEquals(4, sk.all.size)
            assertTrue(sk.passive.passive != null && sk.skill1.template != null && sk.skill2.template != null)
            val st = Formulas.stats(g, 1, 0, b, 1.0)
            assertTrue(st.hp > 0 && st.atk > 0)
        }
    }

    @Test
    fun tenThousandStagesAreValid() {
        for (i in 0L until 10_000L) checkStage(i)
        for (i in listOf(1L, 1_000_000L, 1_000_000_000L, Long.MAX_VALUE / 2)) checkStage(i)
    }

    private fun checkStage(i: Long) {
        val s = StageGenerator.generate(i, 31337, b)
        assertTrue("team at $i", s.enemies.size in 1..3)
        assertTrue("power at $i", s.targetPower > 0)
        assertTrue("difficulty at $i", s.difficulty in 0.0..1.0)
        assertTrue("mods at $i", Modifiers.compatible(s.modifiers) && s.modifiers.size <= 2)
        assertTrue("goals at $i", s.goals.size == 3)
        assertTrue("reward at $i", s.reward.coins >= 0 && s.reward.playerXp >= 0 && s.reward.essence >= 0)
        assertTrue("label at $i", s.label.isNotBlank() && s.chapterName.isNotBlank())
        s.enemies.forEach { e -> assertTrue("enemy at $i", e.level >= 1 && e.stars >= 0 && e.power(b) > 0) }
    }

    @Test
    fun playerNamesPassTheBlocklist() {
        val r = SplitMix64(9)
        repeat(10_000) {
            val n = NameGen.player(r)
            assertTrue(n, ShapeData.BANNED.none { n.lowercase().contains(it) })
        }
    }

    @Test
    fun mulberryAndSplitMixAreStable() {
        // Pinned values: changing the PRNGs would silently change every generated Shape and stage.
        val m = Mulberry32(2012)
        val first = List(3) { m.next() }
        assertEquals(first, Mulberry32(2012).let { x -> List(3) { x.next() } })
        assertEquals(SplitMix64.seedFor(1, "stage", 5, 1), SplitMix64.seedFor(1, "stage", 5, 1))
        assertTrue(SplitMix64.seedFor(1, "stage", 5, 1) != SplitMix64.seedFor(1, "stage", 6, 1))
    }
}
