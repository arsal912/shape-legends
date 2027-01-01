package com.zunogen.shapelegends.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

/** The clock guard (spec: clock jumps). Untrusted time only pauses time-based rewards. */
class ClockGuardTest {
    private var wall = 1_800_000_000_000L
    private var up = 5_000_000L
    private val t = SystemTime({ wall }, { up }, { ZoneId.of("UTC") })

    private fun advance(ms: Long) { wall += ms; up += ms }

    @Test
    fun normalTimePassingIsTrusted() {
        advance(3 * 3_600_000L)
        assertTrue(t.trusted(wall - 60_000))
    }

    @Test
    fun backwardJumpIsNotTrusted() {
        advance(60_000)
        wall -= 2 * 3_600_000L
        assertFalse(t.trusted(0))
    }

    @Test
    fun bigForwardJumpInsideASessionIsNotTrusted() {
        wall += 3 * 86_400_000L
        assertFalse(t.trusted(0))
    }

    @Test
    fun timeBeforeTheLastTrustedTimeIsNotTrusted() {
        // A fresh launch after setting the clock back a day: elapsed time agrees, the save does not.
        assertFalse(t.trusted(wall + 86_400_000L))
        // Small differences (under 10 minutes) are tolerated.
        assertTrue(t.trusted(wall + 5 * 60_000L))
    }

    @Test
    fun timeZoneChangesDoNotCountAsJumps() {
        val z = SystemTime({ wall }, { up }, { ZoneId.of("Asia/Karachi") })
        advance(60_000)
        assertTrue(z.trusted(wall - 1_000))
    }
}
