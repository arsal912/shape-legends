package com.zunogen.shapelegends.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp

/** A CSS-style elliptical radial gradient ("ellipse rx ry at cx cy"), in design dp. */
data class Glow(val cx: Float, val cy: Float, val rx: Float, val ry: Float, val color: Color, val to: Color = Color.Transparent)

fun DrawScope.drawGlow(g: Glow, dx: Float = 0f) {
    val d = density
    val c = Offset((g.cx + dx) * d, g.cy * d)
    scale(1f, g.ry / g.rx, c) {
        drawCircle(Brush.radialGradient(listOf(g.color, g.to), center = c, radius = g.rx * d), radius = g.rx * d * 1.5f, center = c)
    }
}

/**
 * Screen background: base colour plus glows. The design frame is 800 dp wide; on wider screens the
 * glows keep their position relative to the centre so composition stays balanced.
 */
fun Modifier.screenBackground(base: Color, vararg glows: Glow): Modifier = drawBehind {
    drawRect(base)
    val dx = (size.width / density - 800f) / 2f
    glows.forEach { drawGlow(it, dx) }
}

fun Modifier.verticalGradient(colors: List<Color>): Modifier = drawBehind { drawRect(Brush.verticalGradient(colors)) }

/** Draws SVG-path decorations laid out on the 800×360 design canvas, centred horizontally. */
@Composable
fun DesignDecor(parts: List<IconPart>, modifier: Modifier = Modifier.fillMaxSize(), alignBottom: Boolean = false, center: Boolean = true) {
    Canvas(modifier) {
        val k = density
        val dx = if (center) (size.width / k - 800f) / 2f else 0f
        val dy = if (alignBottom) size.height / k - 360f else 0f
        scale(k, k, Offset.Zero) {
            translateDecor(dx, dy, parts)
        }
    }
}

private fun DrawScope.translateDecor(dx: Float, dy: Float, parts: List<IconPart>) {
    drawContext.transform.translate(dx, dy)
    for (p in parts) {
        val path = com.zunogen.shapelegends.ui.fighter.PathCache.get(p.d, p.evenOdd)
        p.fill?.let { drawPath(path, it, alpha = p.alpha) }
        p.stroke?.let { drawPath(path, it, alpha = p.alpha, style = androidx.compose.ui.graphics.drawscope.Stroke(p.strokeWidth)) }
    }
    drawContext.transform.translate(-dx, -dy)
}

val DesignWidth = 800.dp
