package com.zunogen.shapelegends.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.ui.theme.RussoOne
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoBrush
import com.zunogen.shapelegends.ui.theme.ZunoColors
import com.zunogen.shapelegends.ui.theme.ZunoMotion

/** Press feedback from the design: scale to 0.96 while pressed, plus a tap cue. */
fun Modifier.pressable(
    enabled: Boolean = true,
    role: Role = Role.Button,
    label: String? = null,
    cue: (UiFeedback) -> Unit = { it.tap() },
    onClick: () -> Unit,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && enabled) ZunoMotion.pressScale else 1f, tween(ZunoMotion.instant), label = "press")
    val fx = LocalFeedback.current
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .let { if (label != null) it.semantics { contentDescription = label } else it }
        .clickable(interaction, indication = null, enabled = enabled, role = role) { cue(fx); onClick() }
}

enum class ButtonKind { Primary, Secondary, Reward, Danger, Alert, Success, Ghost, Disabled }

private fun ButtonKind.brush(): Brush = when (this) {
    ButtonKind.Primary -> ZunoBrush.primaryButton
    ButtonKind.Secondary -> Brush.linearGradient(listOf(ZunoColors.surfaceRaised2, ZunoColors.surfaceRaised2))
    ButtonKind.Reward -> ZunoBrush.reward
    ButtonKind.Danger -> Brush.linearGradient(listOf(ZunoColors.surfaceRaised2, ZunoColors.surfaceRaised2))
    ButtonKind.Success -> ZunoBrush.success
    ButtonKind.Alert -> ZunoBrush.danger
    ButtonKind.Ghost -> Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
    ButtonKind.Disabled -> Brush.linearGradient(listOf(ZunoColors.disabledFill, ZunoColors.disabledFill))
}

private fun ButtonKind.content(): Color = when (this) {
    ButtonKind.Primary, ButtonKind.Success, ButtonKind.Alert -> Color.White
    ButtonKind.Secondary, ButtonKind.Ghost -> ZunoColors.textPrimary
    ButtonKind.Reward -> ZunoColors.feedbackRewardInk
    ButtonKind.Danger -> ZunoColors.feedbackDangerText
    ButtonKind.Disabled -> ZunoColors.textOnDisabled
}

private fun ButtonKind.borderColor(): Color? = when (this) {
    ButtonKind.Primary, ButtonKind.Alert -> Color.White.copy(alpha = 0.18f)
    ButtonKind.Secondary, ButtonKind.Ghost -> Color.White.copy(alpha = 0.16f)
    ButtonKind.Danger -> ZunoColors.feedbackDanger.copy(alpha = 0.5f)
    else -> null
}

/**
 * The design's button. [enabled] false keeps it tappable when [onDisabledClick] is set, so locked
 * and insufficient-funds buttons explain themselves instead of doing nothing.
 */
@Composable
fun ZButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Primary,
    height: Dp = 44.dp,
    radius: Dp = 14.dp,
    fontSize: TextUnit = 15.sp,
    display: Boolean = false,
    enabled: Boolean = true,
    onDisabledClick: (() -> Unit)? = null,
    glow: Boolean = kind == ButtonKind.Primary,
    label: String? = null,
    leading: (@Composable RowScope.() -> Unit)? = null,
) {
    val k = if (enabled) kind else ButtonKind.Disabled
    val shape = RoundedCornerShape(radius)
    Row(
        modifier
            .height(height)
            .let { if (glow && enabled) it.shadow(12.dp, shape, ambientColor = ZunoColors.brandViolet, spotColor = ZunoColors.brandViolet) else it }
            .clip(shape)
            .background(k.brush(), shape)
            .let { m -> k.borderColor()?.let { m.border(1.dp, it, shape) } ?: m }
            .pressable(enabled = enabled || onDisabledClick != null, label = label, cue = { if (enabled) it.tap() else it.error() }) {
                if (enabled) onClick() else onDisabledClick?.invoke()
            }
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.let { it(); Spacer(Modifier.width(6.dp)) }
        Text(
            text,
            style = TextStyle(
                fontFamily = if (display) RussoOne else Rubik,
                fontWeight = if (display) FontWeight.Normal else if (kind == ButtonKind.Secondary) FontWeight.SemiBold else FontWeight.Bold,
                fontSize = fontSize, letterSpacing = if (display) 2.sp else 0.sp,
            ),
            color = k.content(), maxLines = 1,
        )
    }
}

/** 44 dp square icon button drawing a multi-part icon. */
@Composable
fun IconSquare(
    spec: IconSpec,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    radius: Dp = 14.dp,
    background: Color = Color(0xD9121933),
    border: Color = Color.White.copy(alpha = 0.14f),
) {
    val shape = RoundedCornerShape(radius)
    Box(
        modifier.size(size).clip(shape).background(background, shape).border(1.dp, border, shape).pressable(label = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { ZIcon(spec, iconSize) }
}

/** 44 dp square icon button (back, settings, close…). */
@Composable
fun IconSquare(
    d: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    stroke: Color = ZunoColors.textPrimary,
    strokeWidth: Float = 2.4f,
    radius: Dp = 14.dp,
    background: Color = Color(0xD9121933),
    border: Color = Color.White.copy(alpha = 0.14f),
    fill: Color? = null,
) {
    val shape = RoundedCornerShape(radius)
    Box(
        modifier.size(size).clip(shape).background(background, shape).border(1.dp, border, shape).pressable(label = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { ZIcon(d, iconSize, stroke = if (fill == null) stroke else null, fill = fill, strokeWidth = strokeWidth) }
}

@Composable
fun BackButton(onClick: () -> Unit, label: String, modifier: Modifier = Modifier) =
    IconSquare(IconPaths.BACK, label, onClick, modifier)

/** Rounded chip-like tappable surface used for small secondary actions. */
@Composable
fun ChipButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    height: Dp = 32.dp,
    shape: Shape = RoundedCornerShape(999.dp),
    fontSize: TextUnit = 13.sp,
) {
    Box(
        modifier.height(height).clip(shape)
            .background(if (selected) ZunoColors.brandIndigo else ZunoColors.surfaceBase, shape)
            .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
            .pressable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = fontSize, color = if (selected) Color.White else ZunoColors.textSoft, maxLines = 1)
    }
}
