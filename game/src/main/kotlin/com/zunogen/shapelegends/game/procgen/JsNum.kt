package com.zunogen.shapelegends.game.procgen

import kotlin.math.abs
import kotlin.math.floor

/** Formats a number the way JavaScript's String(n) does for the values used in path data. */
internal fun jsNum(d: Double): String {
    if (d == floor(d) && abs(d) < 1e15) {
        val l = d.toLong()
        return if (l == 0L) "0" else l.toString()
    }
    return d.toString()
}

internal fun jsNum(i: Int): String = i.toString()

/** JS Math.round: rounds half up (toward +infinity). */
internal fun jsRound(d: Double): Double = floor(d + 0.5)
