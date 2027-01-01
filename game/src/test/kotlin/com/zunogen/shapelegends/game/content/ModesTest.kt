package com.zunogen.shapelegends.game.content

import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.save.ArenaLogic
import com.zunogen.shapelegends.game.save.ChallengeLogic
import com.zunogen.shapelegends.game.save.GameLogic
import com.zunogen.shapelegends.game.save.TowerLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModesTest {
    private val b = Balance()
    private val salt = 123456789L
    private val extremes = listOf(1L, 2L, 10L, 1_000_000L, 1_000_000_000L, Long.MAX_VALUE / 2)

    @Test
    fun towerFloorsAreValidAtAnyHeight() {
        for (f in (1L..400L) + extremes) {
            val t = TowerGenerator.generate(f, salt, b)
            assertTrue("team at $f", t.enemies.isNotEmpty() && t.enemies.size <= 3)
            assertTrue("power at $f", t.targetPower > 0)
            assertTrue("mods at $f", Modifiers.compatible(t.modifiers))
            assertTrue(t.reward.coins >= 0 && t.reward.essence >= 0)
            assertEquals(f % 10 == 0L, t.boss)
            assertEquals(f % 5 == 0L && f % 10 != 0L, t.elite)
            assertEquals(t.boss, t.milestone != null)
            t.enemies.forEach { assertTrue(it.level >= 1 && it.stars >= 0) }
        }
        // Same floor, same content.
        assertEquals(TowerGenerator.generate(37, salt, b), TowerGenerator.generate(37, salt, b))
    }

    @Test
    fun towerIsClimbedInOrder() {
        var s = GameLogic.newGame(salt, 0, b)
        s = TowerLogic.win(s, 2, -1, -1)
        assertEquals(1, s.tower.next)
        s = TowerLogic.win(s, 1, -1, -1)
        s = TowerLogic.win(s, 2, -1, -1)
        assertEquals(3, s.tower.next)
        assertEquals(2, s.tower.best)
        assertEquals(2, s.stats.towerFloors)
    }

    @Test
    fun arenaRanksAndOpponents() {
        assertEquals("Bronze II", ArenaGenerator.rank(1000, b).name)
        assertEquals("Bronze I", ArenaGenerator.rank(1150, b).name)
        assertEquals("Silver II", ArenaGenerator.rank(1200, b).name)
        assertEquals("Silver I", ArenaGenerator.rank(1342, b).name)
        assertEquals("Legend 1", ArenaGenerator.rank(2200, b).name)
        assertEquals("Legend 13", ArenaGenerator.rank(3450, b).name)
        var last = -1L
        for (r in 0..6000 step 25) {
            val o = ArenaGenerator.rank(r, b).order
            assertTrue("order never drops ($r)", o >= last)
            last = o
            assertTrue(ArenaGenerator.nextRankAt(r, b) > r)
            assertTrue(ArenaGenerator.rankStartAt(r, b) <= r)
        }
        for (r in listOf(0, 500, 1000, 1500, 2200, 5000, 1_000_000)) {
            val opps = ArenaGenerator.opponents(r, 3, 20820, salt, b)
            assertEquals(3, opps.size)
            opps.forEach { o ->
                assertTrue(kotlin.math.abs(o.rating - r) <= b.arena.window || o.rating == 0)
                assertEquals(3, o.team.size)
                assertTrue(o.power > 0 && o.winDelta >= 1 && o.lossDelta >= 1)
            }
            assertTrue(opps[0].rating <= opps[2].rating)
        }
        // Elo: beating a stronger player pays more than losing to them costs.
        assertTrue(ArenaGenerator.winDelta(1000, 1200, b) > ArenaGenerator.lossDelta(1000, 1200, b))
        assertEquals(b.arena.kFactor, ArenaGenerator.winDelta(1000, 1000, b) + ArenaGenerator.lossDelta(1000, 1000, b))
    }

    @Test
    fun arenaTicketsRatingAndRankRewards() {
        var s = GameLogic.newGame(salt, 0, b)
        val day = 20820L
        repeat(b.arena.ticketsPerDay) {
            val opp = ArenaLogic.opponents(s, day, b)[2]
            s = ArenaLogic.start(s, opp, day, b)!!
            s = ArenaLogic.finish(s, true, 1000L + it, b)
        }
        assertEquals(0, ArenaLogic.freeTickets(s, day, b))
        assertNull(ArenaLogic.start(s, ArenaLogic.opponents(s, day, b)[0], day, b))
        assertEquals(b.arena.ticketsPerDay, ArenaLogic.freeTickets(s, day + 1, b))
        assertTrue(s.arena.rating > 1000)
        assertEquals(s.arena.rating, s.arena.peak)
        assertEquals(b.arena.ticketsPerDay, s.arena.log.size)
        // Climbing from Bronze II sent at least one rank reward.
        assertTrue(s.inbox.any { it.title.startsWith("Arena:") && it.reward.gems > 0 })
        // A quit costs the loss delta.
        s = s.copy(wallet = s.wallet.copy(tickets = 1))
        val before = s.arena.rating
        val opp = ArenaLogic.opponents(s, day, b)[1]
        s = ArenaLogic.start(s, opp, day, b)!!
        assertEquals(0, s.wallet.tickets)
        s = GameLogic.resolveAbandoned(s, b, 5000)
        assertEquals(before - opp.lossDelta, s.arena.rating)
        assertNull(s.arena.pending)
    }

    @Test
    fun challengesAreValidAndTrackedPerKey() {
        for (day in 20800L..21200L) {
            val d = ChallengeGenerator.daily(day, salt, b, 30)
            assertEquals(3, d.size)
            assertEquals(3, d.map { it.modifiers.first().kind }.toSet().size)
            d.forEach { c ->
                assertTrue(Modifiers.compatible(c.modifiers))
                assertTrue(c.modifiers.size in 1..3 && c.tier in 1..3)
                assertTrue(c.name.isNotBlank())
            }
            val t = ChallengeGenerator.trial(day, salt, b)
            assertTrue(Modifiers.compatible(t.modifiers) && t.endsDay >= day)
        }
        for (p in listOf(0L, 100L, 1_000_000L)) {
            val c = ChallengeGenerator.daily(20820, salt, b, p)[1]
            assertTrue(ChallengeGenerator.enemies(c, 0, salt, b, p).isNotEmpty())
        }
        val week = 20815L
        val w = ChallengeGenerator.weekly(week, salt, b)
        assertTrue(w.modifiers.any { it.kind == ModifierKind.BossRush } && Modifiers.compatible(w.modifiers))
        var s = GameLogic.newGame(salt, 0, b)
        assertEquals(0, ChallengeLogic.rewardFor(s, w).chests)
        repeat(w.steps - 1) { s = ChallengeLogic.win(s, w, 60, 20820, week, b) }
        assertFalse(ChallengeLogic.done(s, w.id))
        // Only the last boss pays the chest.
        assertEquals(1, ChallengeLogic.rewardFor(s, w).chests)
        s = ChallengeLogic.win(s, w, 60, 20820, week, b)
        assertTrue(ChallengeLogic.done(s, w.id))
        assertEquals(RewardSpecZero, ChallengeLogic.rewardFor(s, w))
        val t = ChallengeGenerator.trial(20820, salt, b)
        s = ChallengeLogic.win(s, t, 80, 20820, week, b)
        s = ChallengeLogic.win(s, t, 50, 20820, week, b)
        s = ChallengeLogic.win(s, t, 70, 20820, week, b)
        assertEquals(50L, ChallengeLogic.trialBest(s, t.id))
        assertNotNull(ChallengeGenerator.byId(t.id, 20820, week, salt, b, 0))
        // Next day the old daily keys are dropped.
        val today = ChallengeGenerator.daily(20820, salt, b, 0)[0]
        s = ChallengeLogic.win(s, today, 30, 20820, week, b)
        s = ChallengeLogic.win(s, ChallengeGenerator.daily(20821, salt, b, 0)[0], 30, 20821, week, b)
        assertFalse(today.id in s.challenges.done)
    }

    @Test
    fun boostItemIsSpentOnceAndLastsOneBattle() {
        var s = com.zunogen.shapelegends.game.save.Items.add(GameLogic.newGame(salt, 0, b), "boost", 2)
        s = GameLogic.setBoostItem(s, 4, true)
        val (started, _) = GameLogic.startBattle(s, "campaign", "4", 0)
        assertEquals(1L, started.item("boost"))
        assertTrue(GameLogic.BOOST_ACTIVE in started.flags)
        assertFalse("boostItem:4" in started.flags)
        val after = GameLogic.resolveAbandoned(started, b, 1)
        assertFalse(GameLogic.BOOST_ACTIVE in after.flags)
        // Not armed: nothing is spent.
        val (plain, _) = GameLogic.startBattle(after, "campaign", "4", 2)
        assertEquals(1L, plain.item("boost"))
    }

    private val RewardSpecZero = com.zunogen.shapelegends.game.balance.RewardSpec()
}
