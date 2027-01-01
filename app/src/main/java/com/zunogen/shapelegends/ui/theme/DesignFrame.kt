package com.zunogen.shapelegends.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Size of the design frame the current screen is laid out in (at least 800 × 360 design dp). */
data class FrameSize(val width: Dp, val height: Dp)

val LocalFrameSize = compositionLocalOf { FrameSize(800.dp, 360.dp) }
val LocalReduceMotion = staticCompositionLocalOf { false }

/**
 * Screens are drawn in the design's units: 800 × 360 dp for a phone in landscape. This scales the
 * density so the design's height (or width, on squarer screens) fills the window; the other axis
 * gets extra room, which layouts absorb with weights and anchoring, like the design's frames.
 * [textScale] is the "larger text" setting (1.0 or 1.2); system font scale is capped at 1.3.
 */
@Composable
fun DesignFrame(modifier: Modifier = Modifier, insets: Boolean = true, textScale: Float = 1f, content: @Composable () -> Unit) {
    val base = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxSize().let { if (insets) it.windowInsetsPadding(WindowInsets.safeDrawing) else it }) {
        val scale = minOf(maxHeight.value / 360f, maxWidth.value / 800f).coerceIn(0.6f, 3f)
        val density = Density(base.density * scale, base.fontScale.coerceAtMost(1.3f) * textScale)
        val frame = FrameSize((maxWidth.value / scale).dp, (maxHeight.value / scale).dp)
        CompositionLocalProvider(LocalDensity provides density, LocalFrameSize provides frame) {
            Box(Modifier.fillMaxSize()) { content() }
        }
    }
}
