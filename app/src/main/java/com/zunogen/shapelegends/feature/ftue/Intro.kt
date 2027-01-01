package com.zunogen.shapelegends.feature.ftue

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.BuildConfig
import com.zunogen.shapelegends.LocalApp
import com.zunogen.shapelegends.game.util.localDay
import com.zunogen.shapelegends.feature.common.DesignStage
import com.zunogen.shapelegends.feature.common.at
import com.zunogen.shapelegends.feature.common.atCenter
import com.zunogen.shapelegends.feature.common.atRight
import com.zunogen.shapelegends.game.model.Element
import com.zunogen.shapelegends.game.model.Rarity
import com.zunogen.shapelegends.game.model.ShapeClass
import com.zunogen.shapelegends.game.procgen.GenomeGenerator
import com.zunogen.shapelegends.ui.components.DesignDecor
import com.zunogen.shapelegends.ui.components.Glow
import com.zunogen.shapelegends.ui.components.IconPart
import com.zunogen.shapelegends.ui.components.pressable
import com.zunogen.shapelegends.ui.components.screenBackground
import com.zunogen.shapelegends.ui.fighter.PathCache
import com.zunogen.shapelegends.ui.fighter.ShapeFighter
import com.zunogen.shapelegends.ui.theme.LocalReduceMotion
import com.zunogen.shapelegends.ui.theme.RussoOne
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoColors
import kotlinx.coroutines.delay

/** S01 · Zunogen presents. Auto-continues after 1.5 s; tap to skip. */
@Composable
fun SplashScreen(onDone: () -> Unit) {
    val reduce = LocalReduceMotion.current
    val rise = remember { Animatable(if (reduce) 1f else 0f) }
    var done by remember { mutableStateOf(false) }
    val finish = { if (!done) { done = true; onDone() } }
    LaunchedEffect(Unit) {
        rise.animateTo(1f, tween(600, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)))
        delay(900)
        finish()
    }
    Box(
        Modifier.fillMaxSize()
            .screenBackground(Color(0xFF070A14), Glow(400f, 170f, 340f, 220f, Color(0xFF1A1748), Color(0xFF070A14)))
            .pressable(label = "Zunogen presents. Tap to continue", cue = {}) { finish() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.graphicsLayer { translationY = (1 - rise.value) * 10 * density; val s = 0.94f + 0.06f * rise.value; scaleX = s; scaleY = s },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ZunogenLogo(Modifier.size(112.dp))
            Text("ZUNOGEN", Modifier.padding(start = 10.dp), style = TextStyle(fontFamily = RussoOne, fontSize = 30.sp, letterSpacing = 10.sp, color = ZunoColors.textPrimary))
            Text("PRESENTS", style = TextStyle(fontFamily = Rubik, fontSize = 13.sp, letterSpacing = 4.sp, color = ZunoColors.textSecondary))
        }
        Text(
            "Auto-continues after 1.5 s · tap to skip", Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
            fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textLabel,
        )
    }
}

@Composable
fun ZunogenLogo(modifier: Modifier) {
    Canvas(modifier.semantics { contentDescription = "Zunogen logo" }) {
        val k = size.width / 1024f
        scale(k, k, Offset.Zero) {
            drawRoundRect(
                Brush.linearGradient(listOf(Color(0xFF7C3AED), Color(0xFF4F46E5), Color(0xFF06B6D4)), Offset.Zero, Offset(1024f, 1024f)),
                size = Size(1024f, 1024f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(232f),
            )
            drawPath(PathCache.get("M297 376 H657 L297 720 H657"), Color.White, style = Stroke(104f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(PathCache.get("M748 184 Q748 268 832 268 Q748 268 748 352 Q748 268 664 268 Q748 268 748 184 Z"), Color.White)
        }
    }
}

/** S02 · Title and loading. Loads the save, then shows TAP TO START. */
@Composable
fun LoadingScreen(onStart: () -> Unit) {
    val app = LocalApp.current
    val reduce = LocalReduceMotion.current
    var pct by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = System.nanoTime()
        app.store.load()
        // A battle that was running when the app closed counts as a loss (and costs Arena rating).
        val st = app.store.current
        if (st.pendingBattle != null || st.arena.pending != null) app.store.update { com.zunogen.shapelegends.game.save.GameLogic.resolveAbandoned(it, app.balance, app.time.now()) }
        // Close a finished season before anything shows its numbers.
        app.store.update { com.zunogen.shapelegends.game.save.SeasonLogic.sync(it, app.time.localDay(), app.time.now(), app.balance) }
        if (reduce) { pct = 100f; return@LaunchedEffect }
        // The bar reflects real loading, but never flashes by faster than the design's pacing.
        while (pct < 100f) {
            delay(110)
            val minPct = ((System.nanoTime() - start) / 1_000_000f / 1700f * 100f)
            pct = minOf(100f, maxOf(pct + 7f, minPct))
        }
    }
    val a = remember { GenomeGenerator.generate(2012, Element.Fire, ShapeClass.Blitz, Rarity.Epic) }
    val b = remember { GenomeGenerator.generate(2306, Element.Air, ShapeClass.Striker, Rarity.Rare) }
    Box(
        Modifier.fillMaxSize().screenBackground(
            Color(0xFF0B1020),
            Glow(400f, 120f, 420f, 200f, Color(0xFF2A2166)),
        ),
    ) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x66140F2E)))))
        DesignDecor(
            listOf(
                IconPart("M-400 300 L-310 262 L-240 286 L-160 250 L-80 284 L0 300 L90 248 L160 282 L250 236 L330 276 L400 244 L480 280 L560 238 L640 276 L720 242 L800 270 L880 244 L960 278 L1040 240 L1120 272 L1200 252 L1200 360 L-400 360 Z", fill = ZunoColors.surfaceRaised),
                IconPart("M-400 300 H1200 V460 H-400 Z", fill = ZunoColors.surfaceSunken),
                IconPart("M-400 300 H1200 V302 H-400 Z", fill = Color(0xFF5EEAD4), alpha = 0.4f),
            ),
            alignBottom = true,
        )
        DesignStage {
            ShapeFighter(a, 130.dp, Modifier.at(70.dp, 168.dp), animate = true)
            ShapeFighter(b, 130.dp, atRight(70.dp, 168.dp), flip = true, animate = true)
            Column(atCenter(40.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                GameMark(Modifier.size(64.dp))
                Text(
                    "SHAPE LEGENDS",
                    style = TextStyle(
                        fontFamily = RussoOne, fontSize = 46.sp, lineHeight = 50.sp, letterSpacing = 2.sp, color = ZunoColors.textPrimary,
                        shadow = Shadow(Color(0xFF3B1A8C), Offset(0f, 8f), 0f),
                    ),
                )
                Text("ELEMENTAL CLASH", style = TextStyle(fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, letterSpacing = 6.sp, color = ZunoColors.brandMint))
            }
            Column(atCenter(222.dp).width(320.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (pct < 100f) {
                    val shape = RoundedCornerShape(5.dp)
                    Box(Modifier.width(320.dp).height(10.dp).clip(shape).background(ZunoColors.surfaceRaised2).border(1.dp, ZunoColors.lineDefault, shape)) {
                        Box(Modifier.fillMaxWidth(pct / 100f).height(10.dp).background(Brush.horizontalGradient(listOf(ZunoColors.brandViolet, ZunoColors.brandCyan))))
                    }
                    val step = if (pct < 35) "Loading Shapes…" else if (pct < 70) "Building arenas…" else "Waking the fighters…"
                    Text("$step ${pct.toInt()}%", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                } else {
                    val blink = if (reduce) 1f else rememberInfiniteTransition(label = "blink").animateFloat(1f, 0.55f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "b").value
                    val shape = RoundedCornerShape(999.dp)
                    Box(
                        Modifier.alpha(blink).height(48.dp).clip(shape).background(Color(0xD9121933)).border(1.dp, Color(0x995EEAD4), shape)
                            .pressable(label = "Tap to start") { onStart() }.padding(horizontal = 28.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("TAP TO START", style = TextStyle(fontFamily = RussoOne, fontSize = 18.sp, letterSpacing = 3.sp, color = Color.White)) }
                }
            }
            Text(
                "Tip: Fire beats Air, Air beats Earth, Earth beats Water, Water beats Fire.",
                Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp).width(480.dp),
                fontFamily = Rubik, fontSize = 12.sp, lineHeight = 16.sp, color = ZunoColors.textSoft, textAlign = TextAlign.Center,
            )
            Text("v${BuildConfig.VERSION_NAME.substringBefore('-')}", Modifier.align(Alignment.BottomEnd).padding(end = 24.dp, bottom = 16.dp), fontFamily = Rubik, fontSize = 11.sp, color = ZunoColors.textLabel)
        }
    }
}

/** The game's mark from S02: hexagon, triangle and circle. */
@Composable
fun GameMark(modifier: Modifier) {
    Canvas(modifier) {
        val k = size.width / 68f
        scale(k, k, Offset.Zero) {
            val hex = PathCache.get("M30 4 L54 18 L54 46 L30 60 L6 46 L6 18 Z")
            drawPath(hex, Color(0xFF7C3AED)); drawPath(hex, Color(0xFF3B1A8C), style = Stroke(3f, join = StrokeJoin.Round))
            val tri = PathCache.get("M44 22 L64 58 L24 58 Z")
            drawPath(tri, Color(0xFF06B6D4), alpha = 0.95f); drawPath(tri, Color(0xFF0B4D5C), style = Stroke(3f, join = StrokeJoin.Round))
            drawCircle(Color(0xFFFFC83D), 8f, Offset(22f, 30f)); drawCircle(Color(0xFF7A4E00), 8f, Offset(22f, 30f), style = Stroke(3f))
        }
    }
}

