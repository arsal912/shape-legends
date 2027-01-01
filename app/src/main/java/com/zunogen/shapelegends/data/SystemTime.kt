package com.zunogen.shapelegends.data

import android.os.SystemClock
import com.zunogen.shapelegends.game.util.TimeSource
import java.time.ZoneId

/**
 * Wall clock plus clock-manipulation guard. Within a session, wall time is compared against
 * elapsed real time: a backward jump of more than 10 minutes, or a forward jump of more than
 * about 48 hours beyond elapsed time, marks time as untrusted until it is consistent again.
 * Untrusted time only pauses time-based rewards; it never removes progress.
 */
class SystemTime(
    private val wall: () -> Long = System::currentTimeMillis,
    private val elapsed: () -> Long = SystemClock::elapsedRealtime,
    private val zoneOf: () -> ZoneId = ZoneId::systemDefault,
) : TimeSource {
    private val startWall = wall()
    private val startElapsed = elapsed()

    override fun now(): Long = wall()
    override fun zone(): ZoneId = zoneOf()

    /** Wall time predicted from elapsed real time since launch. */
    private fun expected(): Long = startWall + (elapsed() - startElapsed)

    /** True when wall time is consistent with elapsed time and with the last trusted time on disk. */
    fun trusted(lastTrustedWall: Long): Boolean {
        val now = now()
        val drift = now - expected()
        if (drift < -BACKWARD_LIMIT || drift > FORWARD_LIMIT) return false
        if (lastTrustedWall > 0 && now < lastTrustedWall - BACKWARD_LIMIT) return false
        return true
    }

    companion object {
        const val BACKWARD_LIMIT = 10 * 60 * 1000L
        const val FORWARD_LIMIT = 48 * 60 * 60 * 1000L
    }
}
