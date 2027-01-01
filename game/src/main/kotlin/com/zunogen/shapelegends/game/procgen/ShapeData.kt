package com.zunogen.shapelegends.game.procgen

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Static part data, ported from `Component.D` in design/canvas/project/ShapeFighter.dc.html.
 * Path strings are SVG path data in a 200×220 figure box centred on (100, 108). Lists keep the
 * exact order of the JS reference because the genome stores indices into them.
 */
object ShapeData {
    internal fun c(cx: Double, cy: Double, r: Double): String =
        "M${jsNum(cx - r)} ${jsNum(cy)} A${jsNum(r)} ${jsNum(r)} 0 1 0 ${jsNum(cx + r)} ${jsNum(cy)} " +
            "A${jsNum(r)} ${jsNum(r)} 0 1 0 ${jsNum(cx - r)} ${jsNum(cy)} Z "

    internal fun c(cx: Number, cy: Number, r: Number) = c(cx.toDouble(), cy.toDouble(), r.toDouble())

    private fun r(x: Int, y: Int, w: Int, h: Int): String =
        "M$x $y L${x + w} $y L${x + w} ${y + h} L$x ${y + h} Z "

    internal fun sp(cx: Number, cy: Number, r: Number): String {
        val x = cx.toDouble(); val y = cy.toDouble(); val rr = r.toDouble()
        return "M${jsNum(x)} ${jsNum(y - rr)} Q${jsNum(x)} ${jsNum(y)} ${jsNum(x + rr)} ${jsNum(y)} " +
            "Q${jsNum(x)} ${jsNum(y)} ${jsNum(x)} ${jsNum(y + rr)} Q${jsNum(x)} ${jsNum(y)} ${jsNum(x - rr)} ${jsNum(y)} " +
            "Q${jsNum(x)} ${jsNum(y)} ${jsNum(x)} ${jsNum(y - rr)} Z "
    }

    private fun x(cx: Int, cy: Int): String =
        "M${cx - 6} ${cy - 5} L${cx - 4} ${cy - 7} L${cx + 6} ${cy + 3} L${cx + 4} ${cy + 5} Z " +
            "M${cx + 4} ${cy - 7} L${cx + 6} ${cy - 5} L${cx - 4} ${cy + 5} L${cx - 6} ${cy + 3} Z "

    val RARITY_WEIGHTS = intArrayOf(50, 30, 14, 5, 1)

    val BODIES: Map<String, List<String>> = linkedMapOf(
        "Guardian" to listOf("square", "hexagon", "octagon", "shield"),
        "Blitz" to listOf("triangle", "diamond", "dart", "bolt"),
        "Mystic" to listOf("circle", "star", "crescent", "droplet"),
        "Striker" to listOf("pentagon", "capsule", "cross", "heart"),
    )

    /** Body outline in a 100×100 box centred on 0,0; [top] = head anchor; [face] = x, y, scale. */
    class Body(val d: String, val top: DoubleArray, val face: DoubleArray)

    val BODY: Map<String, Body> = mapOf(
        "square" to Body("M-36 -44 L36 -44 Q44 -44 44 -36 L44 36 Q44 44 36 44 L-36 44 Q-44 44 -44 36 L-44 -36 Q-44 -44 -36 -44 Z", d(0, -44), d(0, -2, 1)),
        "hexagon" to Body("M0 -48 L41.6 -24 L41.6 24 L0 48 L-41.6 24 L-41.6 -24 Z", d(0, -46), d(0, 0, 1)),
        "octagon" to Body("M-18.4 -44.3 L18.4 -44.3 L44.3 -18.4 L44.3 18.4 L18.4 44.3 L-18.4 44.3 L-44.3 18.4 L-44.3 -18.4 Z", d(0, -44), d(0, 0, 1)),
        "shield" to Body("M-42 -44 L42 -44 L42 4 Q42 34 0 50 Q-42 34 -42 4 Z", d(0, -44), d(0, -4, 1)),
        "triangle" to Body("M0 -50 L46 42 L-46 42 Z", d(0, -36), d(0, 14, 0.8)),
        "diamond" to Body("M0 -52 L40 0 L0 52 L-40 0 Z", d(0, -40), d(0, 0, 0.8)),
        "dart" to Body("M0 -52 L46 40 L0 22 L-46 40 Z", d(0, -38), d(0, 4, 0.75)),
        "bolt" to Body("M14 -52 L-36 8 L-4 8 L-16 52 L38 -10 L6 -10 Z", d(8, -42), d(0, -1, 0.75)),
        "circle" to Body("M-46 0 A46 46 0 1 0 46 0 A46 46 0 1 0 -46 0 Z", d(0, -46), d(0, 0, 1)),
        "star" to Body("M0 -50 L16.5 -22.7 L47.6 -15.5 L26.6 8.7 L29.4 40.5 L0 28 L-29.4 40.5 L-26.6 8.7 L-47.6 -15.5 L-16.5 -22.7 Z", d(0, -40), d(0, 4, 0.85)),
        "crescent" to Body("M8.3 -47.3 A48 48 0 1 0 46.3 12.5 A36 36 0 1 1 8.3 -47.3 Z", d(-14, -44), d(-24, 12, 0.75)),
        "droplet" to Body("M0 -52 Q30 -14 38 10 A38 38 0 1 1 -38 10 Q-30 -14 0 -52 Z", d(0, -44), d(0, 12, 0.95)),
        "pentagon" to Body("M0 -50 L47.6 -15.5 L29.4 40.5 L-29.4 40.5 L-47.6 -15.5 Z", d(0, -46), d(0, 4, 0.95)),
        "capsule" to Body("M-36 -14 A36 36 0 0 1 36 -14 L36 14 A36 36 0 0 1 -36 14 Z", d(0, -50), d(0, -4, 1)),
        "cross" to Body("M-20 -48 L20 -48 L20 -20 L48 -20 L48 20 L20 20 L20 48 L-20 48 L-20 20 L-48 20 L-48 -20 L-20 -20 Z", d(0, -48), d(0, 0, 0.85)),
        "heart" to Body("M0 46 C-20 30 -50 12 -48 -14 C-46 -38 -16 -46 0 -26 C16 -46 46 -38 48 -14 C50 12 20 30 0 46 Z", d(0, -28), d(0, -2, 0.9)),
    )

    val PATTERNS = listOf("stripes", "dots", "circuit", "cracks", "runes", "scales", "waves", "stars")

    val PATTERN_D: List<String> = buildList {
        add(buildString { for (k in -5..5) { val x = k * 18; append("M${x - 60} 60 L${x - 52} 60 L${x + 68} -60 L${x + 60} -60 Z ") } })
        add(buildString {
            for (r1 in -4..4) for (c1 in -4..4) append(c(c1 * 14 + (if (abs(r1) % 2 != 0) 7 else 0), r1 * 13, 2.6))
        })
        add(r(-40, -20, 30, 3) + r(-13, -20, 3, 22) + c(-11.5, 3, 3.5) + r(10, -34, 3, 26) + r(10, -11, 28, 3) + c(40, -9.5, 3.5) + r(-30, 18, 40, 3) + c(12, 19.5, 3.5) + r(-30, 18, 3, 18))
        add("M-30 -40 L-22 -24 L-30 -12 L-18 4 L-21 4 L-33 -12 L-25 -24 L-33 -40 Z M20 -10 L28 6 L18 22 L26 40 L23 40 L15 22 L25 6 L17 -10 Z M-6 20 L2 30 L-4 44 L-7 44 L-1 30 L-9 20 Z")
        add(buildString {
            for (i4 in 0 until 6) {
                val a4 = (i4 / 6.0) * PI * 2 - PI / 2
                val px = jsRound(cos(a4) * 30 * 10) / 10
                val py = jsRound(sin(a4) * 30 * 10) / 10
                when (i4 % 3) {
                    0 -> append("M${jsNum(px)} ${jsNum(py - 5)} L${jsNum(px + 5)} ${jsNum(py + 4)} L${jsNum(px - 5)} ${jsNum(py + 4)} Z ")
                    1 -> append(c(px, py, 4.0) + c(px, py, 2.0))
                    else -> append("M${jsNum(px)} ${jsNum(py - 5)} L${jsNum(px + 4)} ${jsNum(py)} L${jsNum(px)} ${jsNum(py + 5)} L${jsNum(px - 4)} ${jsNum(py)} Z ")
                }
            }
        })
        add(buildString {
            for (r5 in 0 until 9) {
                val y5 = -48 + r5 * 12
                for (c5 in 0 until 8) {
                    val x5 = -56 + c5 * 16 + (if (r5 % 2 != 0) 8 else 0)
                    append("M${x5 - 7} $y5 A7 7 0 0 0 ${x5 + 7} $y5 L${x5 + 5} $y5 A5 5 0 0 1 ${x5 - 5} $y5 Z ")
                }
            }
        })
        add(buildString {
            for (yy in listOf(-34, -14, 6, 26, 46)) {
                val top = ArrayList<String>(); val bot = ArrayList<String>()
                var xx = -60
                while (xx <= 60) {
                    top.add("$xx ${jsNum(jsRound((yy + 4 * sin(xx / 9.0)) * 10) / 10)}")
                    bot.add(0, "$xx ${jsNum(jsRound((yy + 5 + 4 * sin(xx / 9.0)) * 10) / 10)}")
                    xx += 6
                }
                append("M" + top.joinToString(" L") + " L" + bot.joinToString(" L") + " Z ")
            }
        })
        add(sp(-28, -26, 6) + sp(18, -32, 4) + sp(30, 4, 6) + sp(-12, 10, 4) + sp(-30, 30, 5) + sp(12, 34, 6) + sp(0, -8, 3))
    }

    /** Patterns drawn in the ink colour at low opacity rather than the accent colour. */
    val PATTERN_INK = booleanArrayOf(false, true, false, true, false, true, false, false)

    /** Fill keys for eye paths. */
    enum class Fill { Ink, Accent, White, Dark, C1, C2, Glow }

    class Eyes(val b: String, val p: String, val bf: Fill = Fill.White, val pf: Fill = Fill.Dark)

    val EYES: List<Eyes> = listOf(
        Eyes(c(-13, -4, 7) + c(13, -4, 7), c(-12, -3, 3.5) + c(14, -3, 3.5)),
        Eyes("M-24 -11 L24 -11 Q28 -11 28 -7 L28 0 Q28 4 24 4 L-24 4 Q-28 4 -28 0 L-28 -7 Q-28 -11 -24 -11 Z", r(-18, -6, 10, 4) + r(8, -6, 10, 4), Fill.Ink, Fill.Accent),
        Eyes(c(-13, -3, 7) + c(13, -3, 7), c(-12, -2, 3.2) + c(12, -2, 3.2) + "M-23 -15 L-5 -9 L-6 -6 L-24 -12 Z M23 -15 L5 -9 L6 -6 L24 -12 Z"),
        Eyes("M-20 -4 A7 7 0 0 0 -6 -4 Z M6 -4 A7 7 0 0 0 20 -4 Z", c(-13, -1, 2.6) + c(13, -1, 2.6)),
        Eyes(c(0, -4, 11), c(1, -3, 5)),
        Eyes(c(-13, -4, 7) + c(13, -4, 7), sp(-13, -4, 5.5) + sp(13, -4, 5.5)),
        Eyes("", c(-12, -3, 4) + c(12, -3, 4)),
        Eyes(c(-13, -4, 9) + c(13, -4, 9), c(-13, -4, 3) + c(13, -4, 3)),
        Eyes("M-20 -6 L-6 -6 L-6 -2 A7 7 0 0 1 -20 -2 Z M6 -6 L20 -6 L20 -2 A7 7 0 0 1 6 -2 Z", c(-12, -1, 3) + c(14, -1, 3)),
        Eyes(r(-20, -10, 13, 11) + r(7, -10, 13, 11), r(-15, -6, 4, 4) + r(12, -6, 4, 4)),
        Eyes("", "M-20 -2 Q-13 -13 -6 -2 Q-13 -8 -20 -2 Z M6 -2 Q13 -13 20 -2 Q13 -8 6 -2 Z"),
        Eyes("", r(-20, -6, 13, 4) + r(7, -6, 13, 4), Fill.White, Fill.White),
    )
    val EYE_NAMES = listOf("round", "visor", "angry", "sleepy", "cyclops", "star", "dots", "wide", "determined", "robot", "happy", "slits")

    /** Pose-driven expression overrides. */
    class Expression(val eyes: Int? = null, val b: String? = null, val p: String? = null, val brows: String? = null, val mouth: Int? = null)

    const val BROWS = "M-23 -15 L-5 -9 L-6 -6 L-24 -12 Z M23 -15 L5 -9 L6 -6 L24 -12 Z"
    val EXPR: Map<String, Expression> = mapOf(
        "hurt" to Expression(b = "", p = "M-20 -9 L-7 -4 L-20 1 L-17 -4 Z M20 -9 L7 -4 L20 1 L17 -4 Z", mouth = 3),
        "ko" to Expression(b = "", p = x(-13, -4) + x(13, -4), mouth = 2),
        "victory" to Expression(eyes = 10, mouth = 1),
        "attack" to Expression(brows = BROWS, mouth = 6),
    )

    val MOUTHS = listOf(
        "M-8 8 Q0 15 8 8 Q0 12 -8 8 Z", "M-9 7 L9 7 Q9 16 0 16 Q-9 16 -9 7 Z", "M-7 9 L7 9 L7 11 L-7 11 Z", c(0, 11, 3.5),
        "M-9 8 Q-4.5 14 0 9 Q4.5 14 9 8 L9 10 Q4.5 16 0 11 Q-4.5 16 -9 10 Z", "M-6 10 Q2 12 9 6 L9 8 Q2 14 -6 12 Z",
        "M-9 9 L-4.5 7 L0 9 L4.5 7 L9 9 L9 11 L4.5 9 L0 11 L-4.5 9 L-9 11 Z", "M-4 9 Q0 12 4 9 Q0 11 -4 9 Z",
    )
    val MOUTH_NAMES = listOf("smile", "grin", "flat", "o", "cat", "smirk", "zigzag", "tiny")

    val LIMBS = listOf("orbs", "mitts", "claws", "blades", "crystals", "gloves")
    val LIMB_D = listOf(
        c(0, 0, 11),
        "M-10 -11 L10 -11 Q12 -11 12 -9 L12 9 Q12 11 10 11 L-10 11 Q-12 11 -12 9 L-12 -9 Q-12 -11 -10 -11 Z",
        "M-12 8 L-8 -12 L-3 2 L0 -14 L3 2 L8 -12 L12 8 Q0 14 -12 8 Z",
        "M0 -16 L8 0 L0 16 L-8 0 Z",
        "M0 -13 L11 -6 L11 6 L0 13 L-11 6 L-11 -6 Z",
        c(0, -2, 10) + "M-8 7 L8 7 L8 13 L-8 13 Z",
    )

    val HEADS = listOf("antenna", "horns", "sprout", "ears", "mohawk", "unihorn", "halo", "flame", "bunny", "fin", "tiara", "crown")

    /** How many head parts each rarity may use (later parts are rarer). */
    val HEAD_ALLOWED = intArrayOf(6, 9, 11, 12, 12)
    val HEAD_D = listOf(
        "M-1.5 0 L-1.5 -18 L1.5 -18 L1.5 0 Z " + c(0, -24, 6),
        "M-24 4 Q-34 -12 -28 -26 Q-22 -12 -12 -2 Z M24 4 Q34 -12 28 -26 Q22 -12 12 -2 Z",
        "M-1.5 2 L1.5 2 L1.5 -12 L-1.5 -12 Z M0 -12 Q-16 -12 -20 -28 Q-4 -28 0 -12 Z M0 -12 Q14 -14 18 -26 Q4 -24 0 -12 Z",
        "M-30 6 L-26 -22 L-8 -4 Z M30 6 L26 -22 L8 -4 Z",
        "M-18 4 L-14 -14 L-8 2 L-2 -22 L4 2 L10 -16 L16 4 Z",
        "M-6 2 L0 -32 L6 2 Z",
        "M-22 -22 A22 7 0 1 0 22 -22 A22 7 0 1 0 -22 -22 Z M-16 -22 A16 4 0 1 1 16 -22 A16 4 0 1 1 -16 -22 Z",
        "M-14 4 Q-20 -14 -8 -26 Q-8 -14 0 -12 Q-2 -24 6 -34 Q8 -18 16 -14 Q20 -4 14 4 Z",
        "M-16 4 Q-26 -30 -14 -38 Q-4 -30 -6 2 Z M16 4 Q26 -30 14 -38 Q4 -30 6 2 Z",
        "M-4 6 Q-6 -20 14 -34 Q8 -16 6 6 Z",
        "M-22 4 L-14 -8 L-6 0 L0 -16 L6 0 L14 -8 L22 4 Z M-4 -21 L0 -27 L4 -21 L0 -15 Z",
        "M-22 4 L-24 -20 L-12 -8 L0 -26 L12 -8 L24 -20 L22 4 Z",
    )

    val BACKS = listOf("wings", "cape", "orbit", "spikes", "disk")

    class Back(val d: String, val rotate: Double, val fill: Fill, val opacity: Double)

    private val SPIKES: String = buildString {
        for (i3 in 0 until 24) {
            val a3 = (i3 / 24.0) * PI * 2
            val rr3 = if (i3 % 2 != 0) 52 else 74
            append(if (i3 != 0) " L" else "M")
            append(jsNum(jsRound(cos(a3) * rr3 * 10) / 10)); append(" "); append(jsNum(jsRound(sin(a3) * rr3 * 10) / 10))
        }
        append(" Z")
    }

    val BACK: List<Back> = listOf(
        Back("M-30 -10 Q-80 -50 -92 -10 Q-70 -12 -78 8 Q-56 0 -60 22 Q-44 6 -30 10 Z M30 -10 Q80 -50 92 -10 Q70 -12 78 8 Q56 0 60 22 Q44 6 30 10 Z", 0.0, Fill.Accent, 0.95),
        Back("M-34 -30 L34 -30 L52 58 Q26 48 0 60 Q-26 48 -52 58 Z", 0.0, Fill.C2, 1.0),
        Back("M-82 0 A82 22 0 1 0 82 0 A82 22 0 1 0 -82 0 Z M-72 0 A72 15 0 1 1 72 0 A72 15 0 1 1 -72 0 Z", -14.0, Fill.Accent, 0.9),
        Back(SPIKES, 0.0, Fill.C1, 0.55),
        Back(c(0, 0, 72) + c(0, 0, 62), 0.0, Fill.Glow, 0.6),
    )

    /** Weapons are drawn at the right hand; grip at 0,0. [front] = drawn over the body. */
    class Weapon(val d: String, val front: Boolean, val rot: Double, val dx: Double, val dy: Double)

    val WEAPONS: Map<String, Weapon> = mapOf(
        "shield" to Weapon("M-8 -24 L20 -24 L20 0 Q20 18 6 28 Q-8 18 -8 0 Z", true, 0.0, 4.0, 0.0),
        "gauntlet" to Weapon(c(0, 0, 15) + "M-6 -13 L0 -24 L6 -13 Z M9 -10 L19 -16 L15 -4 Z M-9 -10 L-19 -16 L-15 -4 Z", true, 0.0, 0.0, 0.0),
        "blade" to Weapon("M-3 -6 L3 -6 L4 -54 L0 -64 L-4 -54 Z M-11 -6 L11 -6 L11 -1 L-11 -1 Z M-2.5 -1 L2.5 -1 L2.5 8 L-2.5 8 Z", false, 28.0, 0.0, 0.0),
        "dagger" to Weapon("M-3 -5 L3 -5 L3.5 -32 L0 -40 L-3.5 -32 Z M-8 -5 L8 -5 L8 -1 L-8 -1 Z", false, 35.0, 0.0, 0.0),
        "staff" to Weapon("M-2.5 40 L2.5 40 L2.5 -44 L-2.5 -44 Z " + c(0, -52, 9), false, 8.0, 0.0, 0.0),
        "orb" to Weapon(c(0, -28, 9) + c(0, -28, 13) + c(0, -28, 11), true, 0.0, 0.0, 0.0),
    )
    val CLASS_WEAPONS: Map<String, List<String>> = mapOf(
        "Guardian" to listOf("shield", "gauntlet"), "Blitz" to listOf("blade", "dagger"),
        "Mystic" to listOf("staff", "orb"), "Striker" to listOf("gauntlet", "blade"),
    )

    /** [primary, secondary, accent, glow] × 4 variants; ink = outline + shading. ARGB ints. */
    class Palette(val ink: Long, val variants: List<LongArray>)

    val PAL: Map<String, Palette> = mapOf(
        "Fire" to Palette(0xFF5C1608, listOf(p(0xFF8A4C, 0xE2401F, 0xFFD166, 0xFF5A36), p(0xFFA94D, 0xE8590C, 0xFFE8A3, 0xFF7A1A), p(0xFF6B8B, 0xD3304F, 0xFFC078, 0xFF4D6D), p(0xFFC14D, 0xF06428, 0xFFF3B0, 0xFFB020))),
        "Water" to Palette(0xFF0A2A66, listOf(p(0x5AA9FF, 0x1F66E0, 0xB8F0FF, 0x2F8BFF), p(0x45C4F5, 0x0B6FA8, 0xE0F7FF, 0x38BDF8), p(0x7C94FF, 0x3A4FD6, 0xC9D6FF, 0x6C8CFF), p(0x3EDBC8, 0x0E7A8A, 0xCFFAF4, 0x2DD4BF))),
        "Earth" to Palette(0xFF3F240C, listOf(p(0xDDA460, 0xA0622A, 0x9BE38F, 0xC98B3A), p(0xD4AE3A, 0x8C6A12, 0xFCE7A0, 0xC9A227), p(0xC08A63, 0x7A4A2E, 0xFAD6B0, 0xB7835A), p(0xA6AE6E, 0x5F6B2E, 0xECF7B0, 0x9CA36B))),
        "Air" to Palette(0xFF0D4A3F, listOf(p(0x8AF3DE, 0x2BB596, 0xFFFFFF, 0x5EEAD4), p(0xB2F5D6, 0x33C48A, 0xF0FFF8, 0x7CF0B8), p(0xA0E6FF, 0x3AA0CF, 0xF2FDFF, 0x7DD3FC), p(0xCFF5C4, 0x5DB865, 0xFFFFFF, 0xA3E9A0))),
        "Light" to Palette(0xFF5E3F00, listOf(p(0xFFE47E, 0xF2B126, 0xFFFFFF, 0xFFD84D), p(0xFFF2B3, 0xE6C043, 0xFFFDF2, 0xFFE680), p(0xFFD3A8, 0xF29A55, 0xFFF6E0, 0xFFBE7A), p(0xF4EEFF, 0xC9B8FF, 0xFFE27A, 0xE9DDFF))),
        "Shadow" to Palette(0xFF22074F, listOf(p(0xBE7BFF, 0x6A2BD0, 0xF5B8FF, 0xB04BFF), p(0x9A6BFF, 0x4A1E96, 0xD6C8FF, 0x8B5CF6), p(0xE15AF0, 0x86198F, 0xFBD3FF, 0xD946EF), p(0x7275F5, 0x2F2C80, 0xB4BEFF, 0x6366F1))),
    )

    val NAME_A = listOf("Va", "Ze", "Ko", "Ri", "Mo", "Ty", "Lu", "Ka", "Xi", "Ro", "Na", "Qu", "Bo", "Sa", "Fen", "Dra", "Pi", "Gor", "Ny", "Ju")
    val NAME_B = listOf("", "", "x", "r", "n", "l", "v", "z", "th", "sh")
    val NAME_C = listOf("a", "o", "ix", "on", "us", "el", "ar", "yn", "ek", "ia", "um", "os")
    val EPI_E: Map<String, List<String>> = mapOf(
        "Fire" to listOf("Ember", "Blaze", "Cinder", "Flare"), "Water" to listOf("Tide", "Ripple", "Torrent", "Frost"),
        "Earth" to listOf("Stone", "Quake", "Moss", "Granite"), "Air" to listOf("Gale", "Zephyr", "Storm", "Breeze"),
        "Light" to listOf("Dawn", "Radiant", "Gleam", "Solar"), "Shadow" to listOf("Dusk", "Void", "Umbra", "Eclipse"),
    )
    val EPI_C: Map<String, List<String>> = mapOf(
        "Guardian" to listOf("Guardian", "Bulwark", "Warden", "Sentinel"), "Blitz" to listOf("Blitz", "Dash", "Bolt", "Rush"),
        "Mystic" to listOf("Mystic", "Sage", "Seer", "Oracle"), "Striker" to listOf("Striker", "Brawler", "Fist", "Champion"),
    )
    val BANNED = listOf("ass", "sex", "fuk", "tit", "cum", "kkk", "dik", "nazi")

    class PoseDef(val rot: Double, val dy: Double, val sx: Double, val sy: Double, val hands: Array<DoubleArray>, val feet: Array<DoubleArray>)

    val POSES: Map<String, PoseDef> = mapOf(
        "idle" to PoseDef(0.0, 0.0, 1.0, 1.0, arrayOf(d(-64, 6), d(64, 6)), arrayOf(d(-24, 62), d(24, 62))),
        "attack" to PoseDef(8.0, 0.0, 1.0, 1.0, arrayOf(d(-58, 18), d(86, -6)), arrayOf(d(-30, 60), d(22, 62))),
        "hurt" to PoseDef(-10.0, 2.0, 1.05, 0.95, arrayOf(d(-58, -18), d(58, -18)), arrayOf(d(-28, 60), d(26, 62))),
        "ko" to PoseDef(-84.0, 30.0, 1.0, 1.0, arrayOf(d(-50, 24), d(50, 30)), arrayOf(d(-20, 58), d(24, 56))),
        "victory" to PoseDef(0.0, -6.0, 1.0, 1.0, arrayOf(d(-54, -44), d(54, -44)), arrayOf(d(-24, 62), d(24, 62))),
    )

    val RARITY_TEXT: Map<String, Long> = mapOf(
        "Common" to 0xFFC3CAD8, "Rare" to 0xFF7DB2FF, "Epic" to 0xFFD4A5FF, "Legendary" to 0xFFFFC83D, "Mythic" to 0xFFFF9BE0,
    )

    const val SILHOUETTE = 0xFF101426
    const val FACE_INK = 0xFF0B1020
    val AURA_OPACITY = doubleArrayOf(0.28, 0.36, 0.46, 0.56, 0.66)
    val MYTHIC_SPARKLE = longArrayOf(0xFFFF5A36, 0xFFFFD84D, 0xFF5EEAD4, 0xFF2F8BFF, 0xFFB04BFF, 0xFFFF9BE0, 0xFFFFFFFF)

    private fun d(vararg v: Number) = DoubleArray(v.size) { v[it].toDouble() }
    private fun p(vararg rgb: Long) = LongArray(rgb.size) { 0xFF000000 or rgb[it] }
}
