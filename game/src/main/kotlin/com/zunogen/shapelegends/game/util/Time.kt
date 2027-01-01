package com.zunogen.shapelegends.game.util

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** Injected clock. Game logic never reads the system clock directly. */
interface TimeSource {
    fun now(): Long
    fun zone(): ZoneId
}

class FixedTime(var millis: Long, private val z: ZoneId = ZoneId.of("UTC")) : TimeSource {
    override fun now(): Long = millis
    override fun zone(): ZoneId = z
}

private fun TimeSource.zoned(): ZonedDateTime = Instant.ofEpochMilli(now()).atZone(zone())

/** Local calendar day as days since 1970-01-01. Daily content and resets key off this. */
fun TimeSource.localDay(): Long = zoned().toLocalDate().toEpochDay()

/** Monday-based week key: the epoch day of this week's Monday. */
fun TimeSource.weekKey(): Long = zoned().toLocalDate().with(DayOfWeek.MONDAY).toEpochDay()

/** Seconds until the next local midnight (daily reset). DST-safe: uses the zone's real next midnight. */
fun TimeSource.secondsToMidnight(): Long {
    val z = zoned()
    val next = z.toLocalDate().plusDays(1).atStartOfDay(zone())
    return ChronoUnit.SECONDS.between(z, next).coerceAtLeast(0)
}

/** Seconds until next Monday 00:00 local time (weekly reset). */
fun TimeSource.secondsToWeekReset(): Long {
    val z = zoned()
    val next = z.toLocalDate().with(DayOfWeek.MONDAY).plusWeeks(1).atStartOfDay(zone())
    return ChronoUnit.SECONDS.between(z, next).coerceAtLeast(0)
}

/** Seconds until the start of local epoch day [day]. */
fun TimeSource.secondsToDay(day: Long): Long {
    val target = java.time.LocalDate.ofEpochDay(day).atStartOfDay(zone())
    return ChronoUnit.SECONDS.between(zoned(), target).coerceAtLeast(0)
}

/** Local epoch day of a wall-clock time. */
fun TimeSource.dayOf(millis: Long): Long = Instant.ofEpochMilli(millis).atZone(zone()).toLocalDate().toEpochDay()
