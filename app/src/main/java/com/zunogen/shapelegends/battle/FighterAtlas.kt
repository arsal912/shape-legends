package com.zunogen.shapelegends.battle

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.zunogen.shapelegends.game.model.Pose
import com.zunogen.shapelegends.game.procgen.Genome
import com.zunogen.shapelegends.ui.fighter.FighterLook
import com.zunogen.shapelegends.ui.fighter.FighterPainter
import com.zunogen.shapelegends.ui.fighter.FighterPainter.drawBackPart
import com.zunogen.shapelegends.ui.fighter.FighterPainter.drawCorePart
import com.zunogen.shapelegends.ui.fighter.FighterPainter.drawLimbPart
import com.zunogen.shapelegends.ui.fighter.FighterPainter.drawWeaponPart
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

/** A pre-rasterized part: draw [bitmap] with its top-left at (−originX, −originY) in part space × 1/[k]. */
class Part(val bitmap: Bitmap, val originX: Float, val originY: Float, val k: Float)

/**
 * Every fighter is rasterized once per battle into a handful of bitmaps (back, weapon, body per
 * expression, limb), so the render loop only draws bitmaps with transforms.
 */
class FighterAtlas(val genome: Genome, skin: Int, val k: Float) {
    val look = FighterLook(genome, FighterPainter.paletteFor(genome, skin))
    val back: Part? = look.back?.let { part(radialBounds(look.backPath!!.getBounds(), 4f)) { drawBackPart(look, false) } }
    val weapon: Part? = look.weapon?.let { part(radialBounds(look.weaponPath!!.getBounds(), 4f)) { drawWeaponPart(look, false) } }
    val limb: Part = part(look.limbPath.getBounds().inflate(3f)) { drawLimbPart(look, false) }
    private val coreBounds: Rect = run {
        val top = look.body.top
        val head = look.headPath.getBounds().translate(top[0].toFloat(), top[1].toFloat())
        val b = look.bodyBounds
        Rect(minOf(b.left, head.left), minOf(b.top, head.top), maxOf(b.right, head.right), maxOf(b.bottom, head.bottom)).inflate(4f)
    }
    val core: Array<Part> = Array(Pose.entries.size) { i -> part(coreBounds) { drawCorePart(look, Pose.entries[i], false) } }
    val weaponFront: Boolean = look.weapon?.front == true

    /** Aura glow behind the fighter: a radial gradient in figure space. */
    val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        val g = look.glow
        val a = com.zunogen.shapelegends.game.procgen.ShapeData.AURA_OPACITY[look.rank].toFloat()
        shader = RadialGradient(0f, 0f, 98f, g.copy(alpha = a).toArgb(), g.copy(alpha = 0f).toArgb(), Shader.TileMode.CLAMP)
    }
    val ink: Int = look.ink.toArgb()
    val accent: Int = look.accent.toArgb()
    val glow: Int = look.glow.toArgb()
    val c1: Int = look.c1.toArgb()

    private fun part(bounds: Rect, draw: DrawScope.() -> Unit): Part {
        val w = max(1, ceil(bounds.width * k).toInt())
        val h = max(1, ceil(bounds.height * k).toInt())
        val img = ImageBitmap(w, h)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(img), Size(w.toFloat(), h.toFloat())) {
            scale(k, k, Offset.Zero) { translate(-bounds.left, -bounds.top) { draw() } }
        }
        return Part(img.asAndroidBitmap(), -bounds.left * k, -bounds.top * k, k)
    }

    fun recycle() {
        back?.bitmap?.recycle(); weapon?.bitmap?.recycle(); limb.bitmap.recycle(); core.forEach { it.bitmap.recycle() }
    }

    private companion object {
        /** Square bounds covering the path at any rotation around the origin. */
        fun radialBounds(b: Rect, pad: Float): Rect {
            val r = max(max(abs(b.left), abs(b.right)), max(abs(b.top), abs(b.bottom))) * 1.42f + pad
            return Rect(-r, -r, r, r)
        }
    }
}
