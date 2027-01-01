package com.zunogen.shapelegends.game.util

import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.save.DailyLogin
import com.zunogen.shapelegends.game.save.GameLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

/** Daily and weekly resets across DST and time zones (spec §21.5). */
class TimeTest {
    private fun at(iso: String, zone: String) = FixedTime(LocalDateTime.parse(iso).atZone(ZoneId.of(zone)).toInstant().toEpochMilli(), ZoneId.of(zone))

    @Test
    fun dayAndWeekKeysFollowLocalMidnight() {
        val before = at("2027-01-03T23:59:59", "Asia/Karachi")
        val after = at("2027-01-04T00:00:01", "Asia/Karachi")
        assertEquals(before.localDay() + 1, after.localDay())
        // 2027-01-04 is a Monday: a new week starts.
        assertEquals(before.weekKey() + 7, after.weekKey())
        assertEquals(after.localDay(), after.weekKey())
        assertEquals(1, before.secondsToMidnight())
    }

    @Test
    fun dstDaysHaveTheirRealLength() {
        // New York springs forward on 2027-03-14 (23-hour day) and falls back on 2027-11-07 (25-hour day).
        assertEquals(23 * 3600L, at("2027-03-14T00:00:00", "America/New_York").secondsToMidnight())
        assertEquals(25 * 3600L, at("2027-11-07T00:00:00", "America/New_York").secondsToMidnight())
        // Resets happen once per local date either way.
        val a = at("2027-03-14T23:30:00", "America/New_York"); val b = at("2027-03-15T00:30:00", "America/New_York")
        assertEquals(a.localDay() + 1, b.localDay())
    }

    @Test
    fun timeZoneChangeNeverGrantsTwoDailyRewardsForOneDate() {
        val bal = Balance()
        var s = GameLogic.newGame(1, 0, bal)
        val karachi = at("2027-01-05T23:00:00", "Asia/Karachi")
        val day = karachi.localDay()
        val week = DailyLogin.cycleStart(day, day)
        s = DailyLogin.claim(s, day, week, bal)
        // Flying west to a zone where it is still the same date: nothing new to claim.
        val ny = FixedTime(karachi.millis, ZoneId.of("America/New_York"))
        assertEquals(day, ny.localDay())
        assertFalse(DailyLogin.available(s, ny.localDay(), week))
        // The next local date opens the next reward.
        assertTrue(DailyLogin.available(s, day + 1, week))
    }

    @Test
    fun longAbsenceKeepsCountersSane() {
        val bal = Balance()
        var s = GameLogic.newGame(1, 0, bal)
        val d0 = 20_820L
        s = DailyLogin.claim(s, d0, DailyLogin.cycleStart(d0, d0), bal)
        val later = d0 + 400
        val week = DailyLogin.cycleStart(later, d0)
        assertTrue(DailyLogin.available(s, later, week))
        assertTrue(week <= later && later - week < 7)
    }
}
