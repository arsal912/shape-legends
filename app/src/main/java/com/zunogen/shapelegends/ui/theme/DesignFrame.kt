package com.zunogen.shapelegends.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Size of the safe design frame the current screen is laid out in (at least 800 × 360 design dp). */
data class FrameSize(val width: Dp, val height: Dp)

val LocalFrameSize = compositionLocalOf { FrameSize(800.dp, 360.dp) }
/** Padding that keeps content clear of cutouts and system bars, in design dp. */
val LocalSafePadding = compositionLocalOf { PaddingValues(0.dp) }
val LocalReduceMotion = staticCompositionLocalOf { false }

/** Applies the safe-area padding: content inside stays clear of cutouts while backgrounds go edge to edge. */
fun Modifier.safeContent(p: PaddingValues): Modifier = this.padding(p)

/**
 * Screens are drawn in the design's units: 800 × 360 dp for a phone in landscape. This scales the
 * density so the design's height (or width, on squarer screens) fills the safe area; the other axis
 * gets extra room, which layouts absorb with weights and anchoring, like the design's frames.
 * [textScale] is the "larger text" setting (1.0 or 1.2); system font scale is capped at 1.3.
 */
@Composable
fun DesignFrame(modifier: Modifier = Modifier, textScale: Float = 1f, content: @Composable () -> Unit) {
    val base = LocalDensity.current
    val dir = LocalLayoutDirection.current
    val insets = WindowInsets.safeDrawing
    BoxWithConstraints(modifier.fillMaxSize()) {
        val l = insets.getLeft(base, dir) / base.density
        val r = insets.getRight(base, dir) / base.density
        val t = insets.getTop(base) / base.density
        val bt = insets.getBottom(base) / base.density
        val safeW = (maxWidth.value - l - r).coerceAtLeast(100f)
        val safeH = (maxHeight.value - t - bt).coerceAtLeast(100f)
        val scale = minOf(safeH / 360f, safeW / 800f).coerceIn(0.6f, 3f)
        val density = Density(base.density * scale, base.fontScale.coerceAtMost(1.3f) * textScale)
        val frame = FrameSize((safeW / scale).dp, (safeH / scale).dp)
        val pad = PaddingValues((l / scale).dp, (t / scale).dp, (r / scale).dp, (bt / scale).dp)
        CompositionLocalProvider(LocalDensity provides density, LocalFrameSize provides frame, LocalSafePadding provides pad) {
            Box(Modifier.fillMaxSize()) { content() }
        }
    }
}
