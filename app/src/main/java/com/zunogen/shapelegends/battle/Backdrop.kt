package com.zunogen.shapelegends.battle

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.zunogen.shapelegends.game.content.Biome
import com.zunogen.shapelegends.game.procgen.SplitMix64

/**
 * Arena background for a biome, generated from a seed and pre-rendered into parallax layers at
 * battle load: sky (static), far ridge, near ridge with pillars, and the ground strip.
 */
class Backdrop(val biome: Biome, seed: Long, val screenW: Int, val screenH: Int, val pxPerDp: Float, worldWdp: Float, quality: Int) {
    val ground = 292f * pxPerDp
    private val viewWdp = screenW / pxPerDp
    /**
     * Layers are smooth gradients and silhouettes, so they are rendered at half resolution and
     * scaled up when drawn. Full-size layers (about 50 MB per battle on a 2400 px screen) could
     * overflow the GPU texture cache and get re-uploaded every frame.
     */
    val scale = 0.5f
    val sky: Bitmap = Bitmap.createBitmap((screenW * scale).toInt().coerceAtLeast(1), (screenH * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    /** Parallax factors: how far each layer moves relative to the world. */
    val factors = floatArrayOf(0.25f, 0.55f, 1f)
    val layers: Array<Bitmap>
    val layerWidthDp: FloatArray

    init {
        val r = SplitMix64(seed)
        val c = Canvas(sky).apply { scale(scale, scale) }
        val top = argb(biome.sky1); val mid = blend(biome.sky1, biome.silhouette, 0.5f); val bottom = argb(biome.sky2)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, ground, intArrayOf(top, mid, blend(biome.sky2, biome.sky1, 0.35f)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, screenW.toFloat(), ground + 4 * pxPerDp, p)
        p.shader = null
        // Sun or moon by time of day.
        val sx = screenW * (0.62f + 0.2f * r.nextDouble().toFloat())
        val sy = ground * (0.32f + 0.18f * r.nextDouble().toFloat())
        val sr = 70f * pxPerDp
        p.shader = RadialGradient(sx, sy, sr * 1.6f, intArrayOf(withAlpha(biome.glow, 0.28f), withAlpha(biome.glow, 0f)), null, Shader.TileMode.CLAMP)
        c.drawCircle(sx, sy, sr * 1.6f, p)
        p.shader = null
        p.color = withAlpha(biome.glow, if (biome.timeOfDay == 2) 0.35f else 0.18f)
        c.drawCircle(sx, sy, sr, p)
        // Stars for night arenas.
        if (biome.timeOfDay == 2 || quality > 0) {
            p.color = withAlpha(biome.glow, 0.6f)
            repeat(if (quality == 0) 10 else 24) { c.drawCircle(r.nextDouble().toFloat() * screenW, r.nextDouble().toFloat() * ground * 0.7f, (1f + r.nextDouble().toFloat() * 1.2f) * pxPerDp, p) }
        }
        val n = if (quality == 0) 2 else 3
        layerWidthDp = FloatArray(3) { i -> viewWdp + (worldWdp - viewWdp).coerceAtLeast(0f) * factors[i] + 40f }
        layers = Array(3) { i ->
            val wdp = layerWidthDp[i]
            val bmp = Bitmap.createBitmap((wdp * pxPerDp * scale).toInt().coerceAtLeast(1), (screenH * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            val lc = Canvas(bmp).apply { scale(scale, scale) }
            when (i) {
                0 -> if (n >= 3) ridge(lc, r, wdp, 0.55f, 96f, 60f, blend(biome.silhouette, biome.sky2, 0.45f), 0.7f)
                1 -> { ridge(lc, r, wdp, 0.78f, 70f, 46f, argb(biome.silhouette), 1f); pillars(lc, r, wdp, blend(biome.silhouette, 0xFF000000, 0.3f)) }
                else -> groundStrip(lc, wdp, r)
            }
            bmp
        }
    }

    private fun ridge(c: Canvas, r: SplitMix64, wdp: Float, baseFrac: Float, amp: Float, step: Float, color: Int, alpha: Float) {
        val path = Path()
        val base = ground * baseFrac + (ground - ground * baseFrac) * 0.6f
        path.moveTo(0f, ground)
        var x = 0f
        path.lineTo(0f, base - amp * 0.4f * pxPerDp)
        while (x < wdp) {
            x += step * (0.6f + r.nextDouble().toFloat() * 0.8f)
            val y = base - (amp * (0.2f + r.nextDouble().toFloat())) * pxPerDp
            path.lineTo(x * pxPerDp, y)
        }
        path.lineTo(wdp * pxPerDp, ground); path.close()
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; this.alpha = (alpha * 255).toInt() }
        c.drawPath(path, p)
    }

    private fun pillars(c: Canvas, r: SplitMix64, wdp: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        var x = 30f + r.nextDouble().toFloat() * 80f
        while (x < wdp) {
            val w = 26f + r.nextDouble().toFloat() * 30f
            val h = 50f + r.nextDouble().toFloat() * 60f
            val path = Path()
            val l = x * pxPerDp; val rr = (x + w) * pxPerDp; val t = ground - h * pxPerDp
            if (r.nextDouble() < 0.5) {
                path.moveTo(l, ground); path.lineTo(l, t + 14 * pxPerDp); path.lineTo((l + rr) / 2, t); path.lineTo(rr, t + 14 * pxPerDp); path.lineTo(rr, ground)
            } else {
                path.moveTo(l, ground); path.lineTo((l + rr) / 2, t); path.lineTo(rr, ground)
            }
            path.close()
            c.drawPath(path, p)
            x += w + 120f + r.nextDouble().toFloat() * 220f
        }
    }

    private fun groundStrip(c: Canvas, wdp: Float, r: SplitMix64) {
        val w = wdp * pxPerDp
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, ground, 0f, screenH.toFloat(), blend(biome.silhouette, 0xFF000000, 0.2f), blend(biome.silhouette, 0xFF000000, 0.7f), Shader.TileMode.CLAMP)
        c.drawRect(0f, ground, w, screenH.toFloat(), p)
        p.shader = null
        p.color = withAlpha(biome.glow, 0.75f)
        c.drawRect(0f, ground, w, ground + 2 * pxPerDp, p)
        // Perspective lines.
        p.color = withAlpha(biome.glow, 0.12f); p.strokeWidth = 2 * pxPerDp
        var x = 60f
        while (x < wdp) {
            val x0 = x * pxPerDp
            c.drawLine(x0, ground, x0 + (x - wdp / 2) * 0.5f * pxPerDp, screenH.toFloat(), p)
            x += 140f + r.nextDouble().toFloat() * 40f
        }
    }


    companion object {
        fun argb(c: Long): Int = c.toInt()
        fun withAlpha(c: Long, a: Float): Int = ((a * 255).toInt() shl 24) or (c.toInt() and 0xFFFFFF)
        fun blend(a: Long, b: Long, t: Float): Int {
            val ai = a.toInt(); val bi = b.toInt()
            fun ch(s: Int) = (((ai shr s) and 0xFF) * (1 - t) + ((bi shr s) and 0xFF) * t).toInt()
            return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
        }
    }
}
