package com.zunogen.shapelegends.ui.fighter

import android.util.LruCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import com.zunogen.shapelegends.game.model.Formulas
import com.zunogen.shapelegends.game.model.Pose
import com.zunogen.shapelegends.game.procgen.Genome
import com.zunogen.shapelegends.game.procgen.ShapeData

/** Parsed SVG path data, shared by every fighter (the part set is small and fixed). */
object PathCache {
    private val cache = object : LruCache<String, Path>(256) {}

    fun get(d: String, evenOdd: Boolean = false): Path {
        val key = if (evenOdd) "e$d" else d
        return cache.get(key) ?: PathParser().parsePathString(d).toPath().also {
            it.fillType = if (evenOdd) PathFillType.EvenOdd else PathFillType.NonZero
            cache.put(key, it)
        }
    }
}

/**
 * Everything needed to draw one fighter, resolved once from its genome. Mirrors the template and
 * renderVals() of design/canvas/project/ShapeFighter.dc.html (SVG viewBox 0 0 200 220).
 */
class FighterLook(val genome: Genome, paletteOverride: Int = -1) {
    private val pal = ShapeData.PAL.getValue(genome.element.label)
    val paletteIndex = if (paletteOverride in 0..3) paletteOverride else genome.palette
    private val cols = pal.variants[paletteIndex]
    val c1 = Color(cols[0]); val c2 = Color(cols[1]); val accent = Color(cols[2]); val glow = Color(cols[3])
    val ink = Color(pal.ink)
    val rank = genome.rarity.ordinal
    val body = ShapeData.BODY.getValue(genome.body)
    val bodyPath = PathCache.get(body.d)
    val bodyBounds: Rect = bodyPath.getBounds()
    val patternPath = if (genome.pattern >= 0) PathCache.get(ShapeData.PATTERN_D[genome.pattern], true) else null
    val patternInk = genome.pattern >= 0 && ShapeData.PATTERN_INK[genome.pattern]
    val limbPath = PathCache.get(ShapeData.LIMB_D[genome.limb], true)
    val headPath = PathCache.get(ShapeData.HEAD_D[genome.head], true)
    val back = if (genome.back >= 0) ShapeData.BACK[genome.back] else null
    val backPath = back?.let { PathCache.get(it.d, true) }
    val weapon = genome.weapon?.let { ShapeData.WEAPONS.getValue(it) }
    val weaponPath = weapon?.let { PathCache.get(it.d, true) }
    val size = genome.size.toFloat()

    fun key(f: ShapeData.Fill): Color = when (f) {
        ShapeData.Fill.Ink -> ink
        ShapeData.Fill.Accent -> accent
        ShapeData.Fill.White -> Color.White
        ShapeData.Fill.C1 -> c1
        ShapeData.Fill.C2 -> c2
        ShapeData.Fill.Glow -> glow
        ShapeData.Fill.Dark -> FACE
    }

    /** Eye base, eye marks, mouth and their fills for a pose (expression overrides). */
    class Face(val b: Path?, val p: Path?, val mouth: Path, val bFill: Color, val bStroke: Boolean, val pFill: Color)

    private val faces = HashMap<Pose, Face>()

    fun face(pose: Pose): Face = faces.getOrPut(pose) {
        val eye = ShapeData.EYES[genome.eyes]
        var b = eye.b; var p = eye.p; var bf = eye.bf; var pf = eye.pf
        var mouth = ShapeData.MOUTHS[genome.mouth]
        ShapeData.EXPR[pose.name.lowercase()]?.let { ex ->
            if (ex.eyes != null) { val e2 = ShapeData.EYES[ex.eyes!!]; b = e2.b; p = e2.p; bf = ShapeData.Fill.White; pf = ShapeData.Fill.Dark }
            else if (ex.p != null) { b = ex.b ?: ""; p = ex.p!!; bf = ShapeData.Fill.White; pf = ShapeData.Fill.Dark }
            if (ex.brows != null) p = p + " " + ex.brows
            if (ex.mouth != null) mouth = ShapeData.MOUTHS[ex.mouth!!]
        }
        Face(
            b = b.takeIf { it.isNotBlank() }?.let { PathCache.get(it) },
            p = p.takeIf { it.isNotBlank() }?.let { PathCache.get(it) },
            mouth = PathCache.get(mouth),
            bFill = key(bf), bStroke = bf == ShapeData.Fill.White, pFill = key(pf),
        )
    }

    companion object {
        val FACE = Color(ShapeData.FACE_INK)
        val SIL = Color(ShapeData.SILHOUETTE)
    }
}

/** Limb and body placement. Defaults come from the design's pose table; battle animation interpolates them. */
class Rig(
    var rot: Float = 0f, var dy: Float = 0f, var sx: Float = 1f, var sy: Float = 1f,
    val hands: FloatArray = FloatArray(4), val feet: FloatArray = FloatArray(4),
    var expression: Pose = Pose.Idle,
) {
    fun set(pose: Pose): Rig {
        val p = ShapeData.POSES.getValue(pose.name.lowercase())
        rot = p.rot.toFloat(); dy = p.dy.toFloat(); sx = p.sx.toFloat(); sy = p.sy.toFloat()
        hands[0] = p.hands[0][0].toFloat(); hands[1] = p.hands[0][1].toFloat(); hands[2] = p.hands[1][0].toFloat(); hands[3] = p.hands[1][1].toFloat()
        feet[0] = p.feet[0][0].toFloat(); feet[1] = p.feet[0][1].toFloat(); feet[2] = p.feet[1][0].toFloat(); feet[3] = p.feet[1][1].toFloat()
        expression = pose
        return this
    }

    fun lerp(a: Rig, b: Rig, t: Float): Rig {
        fun l(x: Float, y: Float) = x + (y - x) * t
        rot = l(a.rot, b.rot); dy = l(a.dy, b.dy); sx = l(a.sx, b.sx); sy = l(a.sy, b.sy)
        for (i in 0 until 4) { hands[i] = l(a.hands[i], b.hands[i]); feet[i] = l(a.feet[i], b.feet[i]) }
        expression = if (t < 0.5f) a.expression else b.expression
        return this
    }

    companion object {
        fun of(pose: Pose) = Rig().set(pose)
    }
}

object FighterPainter {
    private val STROKE_35 = Stroke(width = 3.5f, join = StrokeJoin.Round)
    private val STROKE_25 = Stroke(width = 2.5f, join = StrokeJoin.Round)
    private val STROKE_2 = Stroke(width = 2f, join = StrokeJoin.Round)
    private val STROKE_15 = Stroke(width = 1.5f)
    private val shine = Path().apply { addOval(Rect(-42f, -38f, 10f, -14f)) }
    private val shade = Path().apply { addOval(Rect(-46f, 26f, 66f, 66f)) }
    private val sparkleCache = HashMap<String, Path>()

    /**
     * Draws the whole figure in the 200×220 viewBox space. Call inside a scale(width / 200).
     * [bob] is the idle bob offset in viewBox units (0 to −5).
     */
    fun DrawScope.drawFighter(
        look: FighterLook, rig: Rig, flip: Boolean = false, silhouette: Boolean = false,
        showShadow: Boolean = true, showAura: Boolean = true, bob: Float = 0f, tint: Color? = null,
    ) {
        val sil = silhouette
        val s = look.size
        val ink = if (sil) FighterLook.SIL else (tint ?: look.ink)
        if (showShadow) {
            val rx = Math.round(46 * s).toFloat()
            drawOval(Color.Black, topLeft = Offset(100 - rx, 193f), size = Size(rx * 2, 14f), alpha = 0.35f)
        }
        if (showAura && !sil) {
            drawCircle(
                Brush.radialGradient(listOf(look.glow.copy(alpha = ShapeData.AURA_OPACITY[look.rank].toFloat()), look.glow.copy(alpha = 0f)), center = Offset(100f, 108f), radius = 98f),
                radius = 98f, center = Offset(100f, 108f),
            )
        }
        val f = if (flip) -1f else 1f
        withTransform({
            translate(100f, 108f + rig.dy + bob)
            scale(f * s, s, Offset.Zero)
            rotate(rig.rot, Offset.Zero)
            scale(rig.sx, rig.sy, Offset.Zero)
        }) {
            drawBackPart(look, sil, ink)
            val w = look.weapon
            if (w != null && !w.front) translate(rig.hands[2] + w.dx.toFloat(), rig.hands[3] + w.dy.toFloat()) { drawWeaponPart(look, sil, ink) }
            drawCorePart(look, rig.expression, sil, ink)
            for (i in 0 until 2) {
                translate(rig.feet[i * 2], rig.feet[i * 2 + 1]) { scale(1f, 0.72f, Offset.Zero) { drawLimbPart(look, sil, ink) } }
            }
            for (i in 0 until 2) {
                translate(rig.hands[i * 2], rig.hands[i * 2 + 1]) { drawLimbPart(look, sil, ink) }
            }
            if (w != null && w.front) translate(rig.hands[2] + w.dx.toFloat(), rig.hands[3] + w.dy.toFloat()) { drawWeaponPart(look, sil, ink) }
        }
        if (!sil && look.rank >= 3) {
            val spots = if (look.rank == 4) MYTHIC_SPOTS else LEGEND_SPOTS
            spots.forEachIndexed { i, q ->
                val d = ShapeData.sp(q[0], q[1], q[2])
                val p = sparkleCache.getOrPut(d) { PathCache.get(d) }
                val c = if (look.rank == 4) Color(ShapeData.MYTHIC_SPARKLE[i % 7]) else Color(0xFFFFE7A3)
                drawPath(p, c, alpha = 0.95f)
            }
        }
    }

    /** Back accessory around the root origin (its own rotation included). */
    fun DrawScope.drawBackPart(look: FighterLook, sil: Boolean, ink: Color = look.ink) {
        val b = look.back ?: return
        val fill = if (sil) FighterLook.SIL else look.key(b.fill)
        val line = if (sil) FighterLook.SIL else ink
        rotate(b.rotate.toFloat(), Offset.Zero) {
            drawPath(look.backPath!!, fill, alpha = b.opacity.toFloat())
            drawPath(look.backPath, line, alpha = b.opacity.toFloat(), style = STROKE_2)
        }
    }

    /** Weapon with its grip at the origin. */
    fun DrawScope.drawWeaponPart(look: FighterLook, sil: Boolean, ink: Color = look.ink) {
        val w = look.weapon ?: return
        rotate(w.rot.toFloat(), Offset.Zero) {
            drawPath(look.weaponPath!!, if (sil) FighterLook.SIL else look.accent)
            drawPath(look.weaponPath, if (sil) FighterLook.SIL else ink, style = STROKE_25)
        }
    }

    /** Body (gradient, pattern, shine, shade, outline), face for [expression], and head accessory. */
    fun DrawScope.drawCorePart(look: FighterLook, expression: Pose, sil: Boolean, ink: Color = look.ink) {
        val line = if (sil) FighterLook.SIL else ink
        val bodyFill: Brush = if (sil) Brush.linearGradient(listOf(FighterLook.SIL, FighterLook.SIL)) else {
            val bb = look.bodyBounds
            Brush.linearGradient(listOf(look.c1, look.c2), start = Offset(bb.left, bb.top), end = Offset(bb.left + 0.35f * bb.width, bb.bottom))
        }
        drawPath(look.bodyPath, bodyFill)
        if (!sil) {
            clipPath(look.bodyPath) {
                look.patternPath?.let { drawPath(it, if (look.patternInk) look.ink else look.accent, alpha = if (look.patternInk) 0.18f else 0.3f) }
                rotate(-24f, Offset(-16f, -26f)) { drawPath(shine, Color.White, alpha = 0.22f) }
                drawPath(shade, look.ink, alpha = 0.16f)
            }
        }
        drawPath(look.bodyPath, line, style = STROKE_35)
        if (!sil) {
            val face = look.face(expression)
            val fp = look.body.face
            withTransform({ translate(fp[0].toFloat(), fp[1].toFloat()); scale(fp[2].toFloat(), fp[2].toFloat(), Offset.Zero) }) {
                face.b?.let {
                    drawPath(it, face.bFill)
                    if (face.bStroke) drawPath(it, look.ink, style = STROKE_15)
                }
                face.p?.let { drawPath(it, face.pFill) }
                drawPath(face.mouth, FighterLook.FACE)
            }
        }
        val top = look.body.top
        translate(top[0].toFloat(), top[1].toFloat()) {
            drawPath(look.headPath, if (sil) FighterLook.SIL else look.accent)
            drawPath(look.headPath, line, style = STROKE_25)
        }
    }

    /** One floating limb centred on the origin. */
    fun DrawScope.drawLimbPart(look: FighterLook, sil: Boolean, ink: Color = look.ink) {
        drawPath(look.limbPath, if (sil) FighterLook.SIL else look.c1)
        drawPath(look.limbPath, if (sil) FighterLook.SIL else ink, style = STROKE_25)
    }

    private val LEGEND_SPOTS = listOf(intArrayOf(30, 40, 7), intArrayOf(172, 58, 6), intArrayOf(38, 152, 5), intArrayOf(166, 160, 7))
    private val MYTHIC_SPOTS = LEGEND_SPOTS + listOf(intArrayOf(100, 14, 6), intArrayOf(16, 100, 5), intArrayOf(186, 112, 5))

    /** Palette index for a fighter wearing [skin]. */
    fun paletteFor(genome: Genome, skin: Int): Int = Formulas.skinPalette(genome, skin)
}
