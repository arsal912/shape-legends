package com.zunogen.shapelegends.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.R
import com.zunogen.shapelegends.game.model.Element
import com.zunogen.shapelegends.game.model.Rarity

val RussoOne = FontFamily(Font(R.font.russo_one, FontWeight.Normal))
val Rubik = FontFamily(
    Font(R.font.rubik_400, FontWeight.Normal),
    Font(R.font.rubik_500, FontWeight.Medium),
    Font(R.font.rubik_600, FontWeight.SemiBold),
    Font(R.font.rubik_700, FontWeight.Bold),
)

private fun TypeToken.style(): TextStyle = TextStyle(
    fontFamily = if (role == FontRole.Russo) RussoOne else Rubik,
    fontWeight = FontWeight(weight),
    fontSize = size.sp,
    lineHeight = line.sp,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

@Immutable
data class ZunoTypography(
    val display: TextStyle = ZunoTypeScale.display.style(),
    val h1: TextStyle = ZunoTypeScale.h1.style(),
    val h2: TextStyle = ZunoTypeScale.h2.style(),
    val h3: TextStyle = ZunoTypeScale.h3.style(),
    val body: TextStyle = ZunoTypeScale.body.style(),
    val bodyStrong: TextStyle = ZunoTypeScale.bodyStrong.style(),
    val caption: TextStyle = ZunoTypeScale.caption.style(),
    val label: TextStyle = ZunoTypeScale.label.style(),
    val micro: TextStyle = ZunoTypeScale.micro.style(),
)

/** Recipes used across screens that are more than a single token. */
object ZunoBrush {
    val accent = Brush.linearGradient(listOf(ZunoColors.brandViolet, ZunoColors.brandIndigo, ZunoColors.brandCyan))
    val primaryButton = Brush.verticalGradient(listOf(ZunoColors.brandViolet, ZunoColors.brandIndigo))
    val reward = Brush.verticalGradient(listOf(Color(0xFFFFD966), Color(0xFFFFB82E)))
    val xp = Brush.horizontalGradient(listOf(ZunoColors.brandViolet, ZunoColors.brandCyan))
    val legendary = Brush.linearGradient(listOf(Color(0xFFFFE7A3), Color(0xFFFFC83D), Color(0xFFB7791F), Color(0xFFFFC83D)))
    val mythic = Brush.sweepGradient(listOf(Color(0xFFFF5A36), Color(0xFFFFD84D), Color(0xFF5EEAD4), Color(0xFF2F8BFF), Color(0xFFB04BFF), Color(0xFFFF9BE0), Color(0xFFFF5A36)))
    val danger = Brush.verticalGradient(listOf(Color(0xFFF05252), Color(0xFFC81E1E)))
    val success = Brush.verticalGradient(listOf(Color(0xFF34D399), Color(0xFF16A34A)))
}

fun Element.color(): Color = when (this) {
    Element.Fire -> ZunoColors.elementFireMain
    Element.Water -> ZunoColors.elementWaterMain
    Element.Earth -> ZunoColors.elementEarthMain
    Element.Air -> ZunoColors.elementAirMain
    Element.Light -> ZunoColors.elementLightMain
    Element.Shadow -> ZunoColors.elementShadowMain
}

fun Element.tint(): Color = when (this) {
    Element.Fire -> ZunoColors.elementFireTint
    Element.Water -> ZunoColors.elementWaterTint
    Element.Earth -> ZunoColors.elementEarthTint
    Element.Air -> ZunoColors.elementAirTint
    Element.Light -> ZunoColors.elementLightTint
    Element.Shadow -> ZunoColors.elementShadowTint
}

fun Rarity.frame(): Color = when (this) {
    Rarity.Common -> ZunoColors.rarityCommonFrame
    Rarity.Rare -> ZunoColors.rarityRareFrame
    Rarity.Epic -> ZunoColors.rarityEpicFrame
    Rarity.Legendary -> ZunoColors.rarityLegendaryFrame
    Rarity.Mythic -> ZunoColors.rarityMythicFrame
}

fun Rarity.text(): Color = when (this) {
    Rarity.Common -> ZunoColors.rarityCommonText
    Rarity.Rare -> ZunoColors.rarityRareText
    Rarity.Epic -> ZunoColors.rarityEpicText
    Rarity.Legendary -> ZunoColors.rarityLegendaryText
    Rarity.Mythic -> ZunoColors.rarityMythicText
}

fun Rarity.frameBrush(): Brush = when (this) {
    Rarity.Legendary -> ZunoBrush.legendary
    Rarity.Mythic -> ZunoBrush.mythic
    else -> Brush.linearGradient(listOf(frame(), frame()))
}

val LocalZunoType = staticCompositionLocalOf { ZunoTypography() }

/** Default for every Text: Rubik, CSS-like line height (1.2 em), no extra tracking, no font padding. */
val BaseText = TextStyle(
    fontFamily = Rubik,
    color = ZunoColors.textPrimary,
    letterSpacing = 0.sp,
    lineHeight = 1.2.em,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
)

object Zuno {
    val type: ZunoTypography @Composable get() = LocalZunoType.current
}

@Composable
fun ZunoTheme(content: @Composable () -> Unit) {
    // Material 3 is only the foundation: its colours are mapped to ours so nothing Material shows through.
    val scheme = darkColorScheme(
        primary = ZunoColors.brandViolet, onPrimary = Color.White,
        secondary = ZunoColors.brandCyan, onSecondary = ZunoColors.surfaceBase,
        background = ZunoColors.surfaceBase, onBackground = ZunoColors.textPrimary,
        surface = ZunoColors.surfaceRaised, onSurface = ZunoColors.textPrimary,
        surfaceVariant = ZunoColors.surfaceRaised2, onSurfaceVariant = ZunoColors.textSecondary,
        error = ZunoColors.feedbackDanger, outline = ZunoColors.lineDefault,
    )
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalZunoType provides ZunoTypography(),
            LocalIndication provides NoRippleIndication,
            // Material's default body style (24 sp line height, 0.5 sp tracking) must not leak into our text.
            androidx.compose.material3.LocalTextStyle provides BaseText,
            content = content,
        )
    }
}
