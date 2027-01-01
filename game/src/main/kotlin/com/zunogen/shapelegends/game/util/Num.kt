package com.zunogen.shapelegends.game.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Big-number formatting. Full mode: grouped digits ("12,480"). Compact mode: full digits up to
 * 99,999, then K, M, B, T, then two-letter suffixes aa, ab, … az, ba, … with no upper bound.
 */
object Num {
    private val SUFFIX = listOf("K", "M", "B", "T")

    fun full(n: Long, locale: Locale = Locale.getDefault()): String =
        DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(locale)).format(n)

    fun compact(n: Long, locale: Locale = Locale.getDefault()): String {
        if (n < 0) return "-" + compact(if (n == Long.MIN_VALUE) Long.MAX_VALUE else -n, locale)
        if (n <= 99_999) return full(n, locale)
        return compactDouble(n.toDouble(), locale)
    }

    fun compactDouble(v: Double, locale: Locale = Locale.getDefault()): String {
        if (v.isNaN()) return "0"
        if (v <= 99_999) return full(v.toLong(), locale)
        var tier = 0
        var x = v
        while (x >= 1000 && tier < 4 + 26 * 26) { x /= 1000; tier++ }
        // 999.95 would print as 1000.0: step up a tier instead.
        if (x >= 999.95 && tier < 4 + 26 * 26) { x /= 1000; tier++ }
        val suffix = if (tier <= 4) SUFFIX[tier - 1] else {
            val k = tier - 5
            "" + ('a' + (k / 26) % 26) + ('a' + k % 26)
        }
        val pattern = if (x >= 100) "0" else if (x >= 10) "0.#" else "0.##"
        return DecimalFormat(pattern, DecimalFormatSymbols.getInstance(locale)).format(x) + suffix
    }

    /** "05:12:09" for under a day, "3d 4h" otherwise, as in the design. */
    fun timer(seconds: Long): String {
        val s = seconds.coerceAtLeast(0)
        if (s >= 86_400) return "${s / 86_400}d ${(s % 86_400) / 3600}h"
        return "%02d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
    }

    /** "21d 4h", "4h 12m" or "12m" for short labels like the season chip. */
    fun short(seconds: Long): String {
        val s = seconds.coerceAtLeast(0)
        return when {
            s >= 86_400 -> "${s / 86_400}d ${(s % 86_400) / 3600}h"
            s >= 3600 -> "${s / 3600}h ${(s % 3600) / 60}m"
            else -> "${(s / 60).coerceAtLeast(1)}m"
        }
    }
}
