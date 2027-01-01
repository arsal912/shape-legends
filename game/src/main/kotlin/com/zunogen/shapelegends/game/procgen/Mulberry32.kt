package com.zunogen.shapelegends.game.procgen

/**
 * Mulberry32, bit-for-bit the same as `Component.rng` in design/canvas/project/ShapeFighter.dc.html.
 *
 * Persistent content (fighters, stages, seasons) must only ever use this generator or [SplitMix64]:
 * kotlin.random and java.util.Random are not guaranteed to stay stable across versions.
 */
class Mulberry32(seed: Long) {
    private var a: Int = seed.toInt()

    /** Next value in [0, 1), identical to the JS reference. */
    fun next(): Double {
        a += 0x6D2B79F5
        var t = a
        t = (t xor (t ushr 15)) * (t or 1)
        t = t xor (t + (t xor (t ushr 7)) * (t or 61))
        return ((t xor (t ushr 14)).toLong() and 0xFFFFFFFFL).toDouble() / 4294967296.0
    }

    /** floor(next() * n), the way the JS code picks list entries. */
    fun nextInt(n: Int): Int = (next() * n).toInt()
}

/**
 * SplitMix64, used to derive well-mixed seeds for generators from (salt, type, index, version)
 * and for game-logic randomness (battle variance, AI). Stable and platform independent.
 */
class SplitMix64(seed: Long) {
    private var state: Long = seed

    fun nextLong(): Long {
        state += -0x61c8864680b583ebL
        return mix(state)
    }

    /** Uniform in [0, 1) with 53 bits of precision. */
    fun nextDouble(): Double = (nextLong() ushr 11).toDouble() / (1L shl 53).toDouble()

    fun nextInt(n: Int): Int {
        require(n > 0)
        return ((nextLong() ushr 33) % n).toInt()
    }

    fun nextBoolean(p: Double): Boolean = nextDouble() < p

    fun <T> pick(list: List<T>): T = list[nextInt(list.size)]

    /** A 32-bit seed for [Mulberry32]-based generators such as fighter genomes. */
    fun nextSeed32(): Long = nextLong() ushr 32

    companion object {
        fun mix(z0: Long): Long {
            var z = z0
            z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
            z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
            return z xor (z ushr 31)
        }

        /** Seed for generator [type] at [index] for one install. Used for every piece of procedural content. */
        fun seedFor(salt: Long, type: String, index: Long, version: Int): Long {
            var h = mix(salt xor 0x5348415045L)
            for (c in type) h = mix(h xor c.code.toLong())
            h = mix(h xor index)
            return mix(h xor version.toLong())
        }
    }
}
