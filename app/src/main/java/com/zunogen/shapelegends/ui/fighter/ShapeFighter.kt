package com.zunogen.shapelegends.ui.fighter

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.game.model.Pose
import com.zunogen.shapelegends.game.procgen.Genome
import com.zunogen.shapelegends.ui.fighter.FighterPainter.drawFighter
import com.zunogen.shapelegends.ui.theme.LocalReduceMotion
import com.zunogen.shapelegends.ui.theme.RussoOne
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoColors
import com.zunogen.shapelegends.ui.theme.text

/**
 * The design's ShapeFighter component (figure mode). [px] is the width; height is px × 1.1,
 * as in the design. Everything is drawn from the genome, so any seed renders.
 */
@Composable
fun ShapeFighter(
    genome: Genome,
    px: Dp,
    modifier: Modifier = Modifier,
    pose: Pose = Pose.Idle,
    flip: Boolean = false,
    animate: Boolean = false,
    silhouette: Boolean = false,
    skin: Int = 0,
    showShadow: Boolean = true,
    showAura: Boolean = true,
    label: String? = null,
) {
    val look = remember(genome, skin) { FighterLook(genome, FighterPainter.paletteFor(genome, skin)) }
    val rig = remember(pose) { Rig.of(pose) }
    val reduce = LocalReduceMotion.current
    val bob = if (animate && !reduce) {
        val t = rememberInfiniteTransition(label = "bob")
        t.animateFloat(0f, -5f, infiniteRepeatable(tween(1400, easing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)), RepeatMode.Reverse), label = "bob").value
    } else 0f
    val desc = label ?: if (silhouette) "Undiscovered Shape" else "${genome.name}, ${genome.epithet} (${genome.rarity.label} ${genome.element.label} ${genome.shapeClass.label})"
    Canvas(modifier.size(px, px * 1.1f).semantics { contentDescription = desc }) {
        val k = size.width / 200f
        scale(k, k, Offset.Zero) {
            drawFighter(look, rig, flip = flip, silhouette = silhouette, showShadow = showShadow, showAura = showAura, bob = bob)
        }
    }
}

/** Card mode: figure plus name and "epithet · rarity" under it. */
@Composable
fun ShapeFighterCard(genome: Genome, px: Dp, modifier: Modifier = Modifier, animate: Boolean = false, skin: Int = 0, pose: Pose = Pose.Idle) {
    Column(modifier.width(px), horizontalAlignment = Alignment.CenterHorizontally) {
        ShapeFighter(genome, px, pose = pose, animate = animate, skin = skin)
        Spacer(Modifier.height(4.dp))
        val big = px >= 160.dp
        Text(
            genome.name, Modifier.wrapContentWidth(unbounded = true), fontFamily = RussoOne, fontSize = if (big) 22.sp else if (px >= 100.dp) 14.sp else 11.sp,
            color = ZunoColors.textPrimary, textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
        )
        Text(
            "${genome.epithet} · ${genome.rarity.label}", Modifier.wrapContentWidth(unbounded = true), fontFamily = Rubik, fontSize = if (big) 13.sp else 11.sp,
            color = genome.rarity.text(), textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
        )
    }
}
