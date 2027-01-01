package com.zunogen.shapelegends.game.procgen

import com.zunogen.shapelegends.game.model.Element
import com.zunogen.shapelegends.game.model.Rarity
import com.zunogen.shapelegends.game.model.ShapeClass
import kotlinx.serialization.Serializable

/**
 * A Shape's look and identity (genome v1). Everything is derived from [seed] by [GenomeGenerator],
 * except locked traits, which override a value after its draw. Indices point into [ShapeData] lists.
 */
@Serializable
data class Genome(
    val v: Int = 1,
    val seed: Long,
    val element: Element,
    val shapeClass: ShapeClass,
    val rarity: Rarity,
    val body: String,
    val pattern: Int,
    val eyes: Int,
    val mouth: Int,
    val limb: Int,
    val head: Int,
    val back: Int,
    val weapon: String?,
    val palette: Int,
    val size: Double,
    val name: String,
    val epithetElement: Int,
    val epithetClass: Int,
) {
    val epithet: String
        get() = "the " + ShapeData.EPI_E.getValue(element.label)[epithetElement] + " " + ShapeData.EPI_C.getValue(shapeClass.label)[epithetClass]

    val patternName: String? get() = if (pattern >= 0) ShapeData.PATTERNS[pattern] else null
    val eyesName: String get() = ShapeData.EYE_NAMES[eyes]
    val mouthName: String get() = ShapeData.MOUTH_NAMES[mouth]
    val limbName: String get() = ShapeData.LIMBS[limb]
    val headName: String get() = ShapeData.HEADS[head]
    val backName: String? get() = if (back >= 0) ShapeData.BACKS[back] else null

    /** Stable key for caches (portraits, atlases). */
    val cacheKey: String
        get() = "$v:$seed:${element.ordinal}${shapeClass.ordinal}${rarity.ordinal}:$body:$pattern:$eyes:$mouth:$limb:$head:$back:$weapon:$palette:$size"
}

object GenomeGenerator {
    const val VERSION = 1

    /**
     * Port of `Component.genome(seed, forceElement, forceClass, forceRarity)`. The draw order is fixed:
     * element, class, rarity, body, pattern (2), eyes, mouth, limbs, head, back (2), weapon (2),
     * palette, size, epithet (2), name (3 per try, up to 6 tries).
     */
    fun generate(seed: Long, forceElement: Element? = null, forceClass: ShapeClass? = null, forceRarity: Rarity? = null): Genome {
        val s = seed and 0xFFFFFFFFL
        val r = Mulberry32(s)
        var element = Element.entries[r.nextInt(6)]
        var klass = ShapeClass.entries[r.nextInt(4)]
        val roll = r.next() * 100
        var acc = 0
        var rarity = Rarity.Mythic
        for (i in 0 until 5) {
            acc += ShapeData.RARITY_WEIGHTS[i]
            if (roll < acc) { rarity = Rarity.entries[i]; break }
        }
        if (forceElement != null) element = forceElement
        if (forceClass != null) klass = forceClass
        if (forceRarity != null) rarity = forceRarity
        val rank = rarity.ordinal
        val body = ShapeData.BODIES.getValue(klass.label)[r.nextInt(4)]
        val pa = r.next(); val pb = r.next()
        val pattern = if (pa < 0.65) (pb * 8).toInt() else -1
        val eyes = r.nextInt(12)
        val mouth = r.nextInt(8)
        var limb = r.nextInt(6)
        if (limb == 3 && (klass == ShapeClass.Guardian || klass == ShapeClass.Mystic)) limb = 0
        var head = r.nextInt(12)
        val allowed = ShapeData.HEAD_ALLOWED[rank]
        if (head >= allowed) head %= allowed
        val ba = r.next(); val bb = r.next()
        val back = if (rank >= 2 && (rank == 4 || ba < 0.7)) (bb * 5).toInt() else -1
        val wa = r.next(); val wb = r.next()
        val weapon = if (wa < 0.5) ShapeData.CLASS_WEAPONS.getValue(klass.label)[(wb * 2).toInt()] else null
        val palette = r.nextInt(4)
        val size = jsRound((0.9 + r.next() * 0.2) * 100) / 100
        val ea = r.nextInt(4); val ca = r.nextInt(4)
        var name = ""
        for (t in 0 until 6) {
            val cand = ShapeData.NAME_A[r.nextInt(20)] + ShapeData.NAME_B[r.nextInt(10)] + ShapeData.NAME_C[r.nextInt(12)]
            val low = cand.lowercase()
            val bad = ShapeData.BANNED.any { low.contains(it) }
            name = cand
            if (!bad) break
        }
        return Genome(
            seed = s, element = element, shapeClass = klass, rarity = rarity, body = body, pattern = pattern,
            eyes = eyes, mouth = mouth, limb = limb, head = head, back = back, weapon = weapon, palette = palette,
            size = size, name = name, epithetElement = ea, epithetClass = ca,
        )
    }

    /** Whether a genome obeys the design's compatibility rules (used by fusion and tests). */
    fun isValid(g: Genome): Boolean {
        val bodies = ShapeData.BODIES.getValue(g.shapeClass.label)
        if (g.body !in bodies) return false
        if (g.limb == 3 && (g.shapeClass == ShapeClass.Guardian || g.shapeClass == ShapeClass.Mystic)) return false
        if (g.head !in 0 until ShapeData.HEAD_ALLOWED[g.rarity.ordinal]) return false
        if (g.back >= 0 && g.rarity.ordinal < 2) return false
        if (g.rarity == Rarity.Mythic && g.back < 0) return false
        if (g.weapon != null && g.weapon !in ShapeData.CLASS_WEAPONS.getValue(g.shapeClass.label)) return false
        if (g.pattern !in -1 until ShapeData.PATTERNS.size) return false
        if (g.eyes !in ShapeData.EYES.indices || g.mouth !in ShapeData.MOUTHS.indices) return false
        if (g.palette !in 0..3 || g.size < 0.9 || g.size > 1.1) return false
        return g.name.isNotEmpty()
    }
}
