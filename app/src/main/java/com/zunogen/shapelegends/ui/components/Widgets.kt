package com.zunogen.shapelegends.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.game.util.Num
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoColors
import kotlinx.coroutines.delay

/** The game's currencies with their icons from the design. */
enum class Currency(val label: String, val icon: IconSpec) {
    Coins("Coins", IconSpec(listOf(IconPart("M2 12 A10 10 0 1 0 22 12 A10 10 0 1 0 2 12 Z", Color(0xFFFFC83D), Color(0xFFB7791F), 1.6f), IconPart("M12 7 L14.5 12 L12 17 L9.5 12 Z", fill = Color(0xFFB7791F))))),
    Gems("Gems", IconSpec(listOf(IconPart("M6 4 H18 L22 9 L12 21 L2 9 Z", Color(0xFF5EEAD4), Color(0xFF0F766E), 1.6f)))),
    Cores("Forge Cores", IconSpec(listOf(IconPart("M12 2 L21 7 L21 17 L12 22 L3 17 L3 7 Z", Color(0xFF8B5CF6), Color(0xFF4C1D95), 1.6f), IconPart("M8 12 A4 4 0 1 0 16 12 A4 4 0 1 0 8 12 Z", fill = Color(0xFF4C1D95))))),
    Essence("Essence", IconSpec(listOf(IconPart("M12 2 L19 12 L12 22 L5 12 Z", Color(0xFFF0ABFC), Color(0xFF86198F), 1.4f)))),
    Tickets("Arena Tickets", IconSpec(listOf(IconPart("M3 7 H21 V10 A2 2 0 0 0 21 14 V17 H3 V14 A2 2 0 0 0 3 10 Z", Color(0xFFFCA5A5), Color(0xFF9F1239), 1.4f)))),
    Xp("XP", IconSpec(listOf(IconPart(IconPaths.STAR, Color(0xFFA78BFA), Color(0xFF4C1D95), 1.4f)))),
    SeasonXp("Season XP", IconSpec(listOf(IconPart(IconPaths.FLAME, Color(0xFFFF8A4C), Color(0xFF7C2D12), 1.2f)))),
    Chest("Chest", IconSpec(listOf(IconPart(IconPaths.CHEST, Color(0xFFFFC83D), Color(0xFF7A4E00), 1f), IconPart(IconPaths.CHEST_LOCK, fill = Color(0xFF7A4E00))))),
}

@Composable
fun CurrencyIcon(c: Currency, size: Dp = 18.dp) = ZIcon(c.icon, size)

/** Header currency counter with an optional green "+" that opens the currency's sources. */
@Composable
fun CurrencyPill(c: Currency, amount: Long, onAdd: (() -> Unit)? = null, modifier: Modifier = Modifier, compact: Boolean = true) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier.height(32.dp).clip(shape).background(Color(0xD9121933), shape).border(1.dp, ZunoColors.lineDefault, shape)
            .padding(start = 8.dp, end = if (onAdd != null) 3.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CurrencyIcon(c)
        Text(
            if (compact) Num.compact(amount) else Num.full(amount), fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
            color = ZunoColors.textPrimary, modifier = Modifier.widthIn(min = 44.dp), maxLines = 1,
        )
        if (onAdd != null) {
            Box(
                Modifier.size(26.dp).clip(shape).background(ZunoColors.feedbackSuccess, shape).pressable(label = "Get more ${c.label}", onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) { ZIcon(IconPaths.PLUS, 14.dp, stroke = Color(0xFF052E16), strokeWidth = 3f) }
        }
    }
}

/** Red notification badge (count or dot). */
@Composable
fun Badge(count: Int, modifier: Modifier = Modifier) {
    if (count <= 0) return
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier.height(20.dp).widthIn(min = 20.dp).clip(shape).background(ZunoColors.feedbackAlert, shape).padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center,
    ) { Text(if (count > 99) "99+" else count.toString(), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.White) }
}

@Composable
fun RedDot(modifier: Modifier = Modifier) =
    Box(modifier.size(10.dp).clip(RoundedCornerShape(999.dp)).background(ZunoColors.feedbackAlert))

/** Horizontal bar. [fraction] in 0..1. */
@Composable
fun Bar(fraction: Float, modifier: Modifier = Modifier, height: Dp = 6.dp, fill: Brush = Brush.horizontalGradient(listOf(ZunoColors.brandViolet, ZunoColors.brandCyan)), track: Color = ZunoColors.surfaceRaised2, label: String? = null) {
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(300), label = "bar")
    val shape = RoundedCornerShape(height / 2)
    Box(
        modifier.height(height).clip(shape).background(track, shape)
            .let { if (label != null) it.semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction.coerceIn(0f, 1f), 0f..1f) } else it },
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(f).background(fill, shape))
    }
}

@Composable
fun Bar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 6.dp) =
    Bar(fraction, modifier, height, Brush.horizontalGradient(listOf(color, color)))

/** Small uppercase section label ("DAILY DEALS"). */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, color: Color = ZunoColors.textLabel, size: TextUnit = 12.sp) =
    Text(text, modifier, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = size, letterSpacing = 2.sp, color = color, maxLines = 1)

/** Rounded pill label (element tag, status tag…). */
@Composable
fun Tag(text: String, bg: Color, fg: Color = ZunoColors.surfaceBase, modifier: Modifier = Modifier, height: Dp = 22.dp, fontSize: TextUnit = 12.sp, border: Color? = null, weight: FontWeight = FontWeight.Bold) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier.height(height).clip(shape).background(bg, shape).let { m -> border?.let { m.border(1.dp, it, shape) } ?: m }.padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontFamily = Rubik, fontWeight = weight, fontSize = fontSize, color = fg, maxLines = 1) }
}

/** Raised surface panel. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    radius: Dp = 18.dp,
    color: Color = Color(0xE6121933),
    border: Color = Color.White.copy(alpha = 0.08f),
    padding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    Column(modifier.clip(shape).background(color, shape).border(1.dp, border, shape).padding(padding), content = content)
}

/** Row of star icons; [filled] of [total] are gold. */
@Composable
fun StarRow(filled: Int, total: Int = 3, size: Dp = 14.dp, modifier: Modifier = Modifier, empty: Color = Color.White.copy(alpha = 0.18f)) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(total) { i -> ZIcon(IconPaths.STAR, size, fill = if (i < filled) ZunoColors.feedbackReward else empty) }
    }
}

// ---- Toasts ----------------------------------------------------------------------------------

@Stable
class Toaster {
    var message by mutableStateOf<String?>(null); private set
    var stamp by mutableLongStateOf(0L); private set

    fun show(msg: String) {
        message = msg
        stamp++
    }

    fun clear() { message = null }
}

val LocalToaster = staticCompositionLocalOf { Toaster() }

/** The design's status toast: centred near the top, auto-hides after 1.8 s. */
@Composable
fun BoxScope.ToastHost(toaster: Toaster, top: Dp = 62.dp) {
    val msg = toaster.message
    LaunchedEffect(toaster.stamp) {
        if (toaster.message != null) { delay(1800 + (toaster.message?.length ?: 0) * 12L); toaster.clear() }
    }
    AnimatedVisibility(
        msg != null, Modifier.align(Alignment.TopCenter).offset(y = top),
        enter = fadeIn(tween(150)) + slideInVertically(tween(150)) { -it / 3 }, exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 3 },
    ) {
        val shape = RoundedCornerShape(12.dp)
        Box(
            Modifier.widthIn(max = 420.dp).clip(shape).background(ZunoColors.surfaceRaised2, shape)
                .border(1.dp, Color(0x805EEAD4), shape).padding(horizontal = 14.dp, vertical = 8.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Text(msg ?: toaster.lastShown, fontFamily = Rubik, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = ZunoColors.textPrimary, textAlign = TextAlign.Center)
        }
    }
}

private val Toaster.lastShown: String get() = message ?: ""

// ---- Dialogs ---------------------------------------------------------------------------------

/** Full-screen scrim with a centred dialog card. Tapping the scrim calls [onDismiss] when given. */
@Composable
fun ZDialog(
    onDismiss: (() -> Unit)?,
    modifier: Modifier = Modifier,
    width: Dp = 360.dp,
    scrim: Color = Color(0xCC050814),
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        Modifier.fillMaxSize().background(scrim).clickable(remember { MutableInteractionSource() }, null) { onDismiss?.invoke() },
        contentAlignment = Alignment.Center,
    ) {
        val shape = RoundedCornerShape(20.dp)
        Column(
            modifier.widthIn(max = width).clip(shape).background(ZunoColors.surfaceRaised, shape)
                .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
                .clickable(remember { MutableInteractionSource() }, null) { }
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}
