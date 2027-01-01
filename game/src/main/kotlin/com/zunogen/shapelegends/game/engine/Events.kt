package com.zunogen.shapelegends.game.engine

/** What the renderer and audio should react to. Stored in a preallocated ring, no per-frame allocation. */
enum class EventType { Attack, Hit, Crit, Blocked, PerfectGuard, Ko, Skill, UltimateStart, UltimateHit, Tag, Status, Heal, Projectile, Whiff, Land, Dash, Jump, TimeUp, RoundEnd, Shield, Counter }

class EventRing(capacity: Int = 256) {
    val type = arrayOfNulls<EventType>(capacity)
    val side = IntArray(capacity)
    val x = IntArray(capacity)
    val y = IntArray(capacity)
    val amount = LongArray(capacity)
    val element = IntArray(capacity)
    val extra = IntArray(capacity)
    private val cap = capacity
    var written = 0L
        private set

    fun push(t: EventType, side: Int, x: Int, y: Int, amount: Long = 0, element: Int = -1, extra: Int = 0) {
        val i = (written % cap).toInt()
        type[i] = t; this.side[i] = side; this.x[i] = x; this.y[i] = y; this.amount[i] = amount; this.element[i] = element; this.extra[i] = extra
        written++
    }

    /** Index into the arrays for event number [n] (must be within the last [cap] events). */
    fun slot(n: Long): Int = (n % cap).toInt()

    val capacity: Int get() = cap
}
