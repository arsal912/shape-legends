package com.zunogen.shapelegends.game.content

import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.save.GameLogic
import com.zunogen.shapelegends.game.save.Metric
import com.zunogen.shapelegends.game.save.Progress
import com.zunogen.shapelegends.game.save.SeasonLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeasonTest {
    private val b = Balance()
    private val salt = 42L
    private val day0 = b.season.epochDay + 3

    @Test
    fun seasonsAndPassAreValidAtAnyIndex() {
        for (i in listOf(0L, 1L, 2L, 50L, 1_000_000L, 1_000_000_000L)) {
            val sp = SeasonGenerator.generate(i, salt, b)
            assertEquals(b.season.lengthDays.toLong(), sp.endDay - sp.startDay)
            assertTrue(sp.name.isNotBlank())
            assertEquals(b.season.rivals, SeasonGenerator.rivals(i, salt, b).size)
            for (w in 0..3) {
                val ms = SeasonGenerator.missions(i, w, salt, b) { true }
                assertEquals(b.season.missionsPerWeek, ms.size)
                assertEquals(ms.size, ms.map { it.id }.toSet().size)
                assertTrue(ms.all { it.goal >= 1 && it.xp > 0 })
            }
        }
        // The featured element never repeats back to back.
        for (i in 0L..300L) assertTrue(SeasonGenerator.generate(i, salt, b).element != SeasonGenerator.generate(i + 1, salt, b).element)
        for (t in 1..60) assertTrue(SeasonGenerator.passTier(t, b).reward != com.zunogen.shapelegends.game.balance.RewardSpec())
        assertEquals(1, SeasonGenerator.passTier(10, b).reward.legendaryChests)
        assertEquals(1, SeasonGenerator.passTier(55, b).reward.bonusChests)
        // Locked modes never show up as missions.
        val few = SeasonGenerator.missions(3, 1, salt, b) { false }
        assertTrue(few.none { it.metric in setOf("tower", "arena", "challenges", "forged") })
    }

    @Test
    fun firstSyncKeepsEarnedXp() {
        val s = GameLogic.grant(GameLogic.newGame(salt, 0, b), com.zunogen.shapelegends.game.balance.RewardSpec(seasonXp = 30), b)
        val x = SeasonLogic.sync(s, day0, 0, b)
        assertEquals(30L, x.season.xp)
        assertEquals(0L, x.season.index)
    }

    @Test
    fun passClaimsAndBonusTiers() {
        var s = SeasonLogic.sync(GameLogic.newGame(salt, 0, b), day0, 0, b)
        s = GameLogic.grant(s, com.zunogen.shapelegends.game.balance.RewardSpec(seasonXp = b.season.xpPerTier * 53 + 10), b)
        assertEquals(53, SeasonLogic.tier(s, b))
        assertEquals(50, SeasonLogic.readyTiers(s, b).size)
        assertEquals(3, SeasonLogic.readyBonus(s, b))
        s = SeasonLogic.claimAllPass(s, b)
        assertEquals(0, SeasonLogic.readyCount(s, b))
        assertEquals(3L, s.item("chest:bonus"))
        assertEquals(5L, s.item("chest:legendary"))
        val again = SeasonLogic.claimAllPass(s, b)
        assertEquals(s, again)
    }

    @Test
    fun weeklyMissionsTrackAndReset() {
        var s = SeasonLogic.sync(GameLogic.newGame(salt, 0, b), day0, 0, b)
        val spec = SeasonLogic.current(s, day0, b)
        val week = SeasonLogic.weekKey(day0, spec)
        val wins = SeasonLogic.missions(s, day0, b).firstOrNull { it.metric == "wins" }
            ?: SeasonLogic.missions(s, day0, b).first { it.metric == "featuredWins" }
        s = Progress.track(s, wins.metric, wins.goal, day0, week)
        assertTrue(SeasonLogic.missionReady(s, wins, week))
        val xp = s.season.xp
        s = SeasonLogic.claimMission(s, wins, week, b)
        assertEquals(xp + wins.xp, s.season.xp)
        assertFalse(SeasonLogic.missionReady(s, wins, week))
        // Next week: fresh counters, the season total keeps going.
        s = Progress.track(s, wins.metric, 1, day0 + 7, week + 7)
        assertEquals(1L, s.season.missionProgress["w${week + 7}:${wins.metric}"])
        assertEquals(wins.goal + 1, s.season.missionProgress["s:${wins.metric}"])
        assertFalse(s.season.missionProgress.containsKey("w$week:${wins.metric}"))
    }

    @Test
    fun rolloverRewardsOnlyThePlayedSeasonAndIsIdempotent() {
        var s = SeasonLogic.sync(GameLogic.newGame(salt, 0, b), day0, 0, b)
        s = Progress.track(s, Metric.WINS, 12, day0, b.season.epochDay)
        s = GameLogic.grant(s, com.zunogen.shapelegends.game.balance.RewardSpec(seasonXp = 4_000), b)
        s = s.copy(arena = s.arena.copy(rating = 1600))
        // Away for three seasons.
        val later = day0 + 3L * b.season.lengthDays
        val x = SeasonLogic.sync(s, later, 1, b)
        assertEquals(SeasonGenerator.indexFor(later, b), x.season.index)
        assertEquals(0L, x.season.xp)
        assertEquals(0L, x.season.pendingEnd)
        assertEquals(x.season.index, x.season.pendingIntro)
        assertTrue(x.inbox.any { it.kind == "season" && it.title.startsWith("Season 1") })
        assertTrue(x.inbox.any { it.title == "Unclaimed pass rewards" })
        assertEquals(1300, x.arena.rating)
        assertNotNull(x.lastSeason)
        assertEquals(12L, x.lastSeason!!.wins)
        assertTrue("Ember Rift Veteran" in x.profile.titles)
        assertEquals(x, SeasonLogic.sync(x, later, 2, b))
        // A season with no Season XP sends nothing.
        val idle = SeasonLogic.sync(x, later + b.season.lengthDays, 3, b)
        assertEquals(x.inbox.size, idle.inbox.size)
        assertEquals(-1L, idle.season.pendingEnd)
    }

    @Test
    fun rivalBoardIsRankedAndMovesWithTime() {
        val s = SeasonLogic.sync(GameLogic.newGame(salt, 0, b), day0, 0, b)
        val spec = SeasonLogic.current(s, day0, b)
        val early = SeasonLogic.board(s, spec, 1.0, 5_000, b)
        val late = SeasonLogic.board(s, spec, 27.0, 5_000, b)
        assertEquals(b.season.rivals + 1, early.size)
        assertTrue(early.zipWithNext().all { (a, c) -> a.score >= c.score })
        assertTrue(late.first { it.me }.rank > early.first { it.me }.rank)
        assertEquals(early.first { it.me }.rank, SeasonLogic.rank(s, spec, 1.0, 5_000, b))
    }
}
