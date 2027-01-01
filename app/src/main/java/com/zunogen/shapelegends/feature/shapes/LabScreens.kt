package com.zunogen.shapelegends.feature.shapes

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.LocalApp
import com.zunogen.shapelegends.audio.Cue
import com.zunogen.shapelegends.feature.common.DesignStage
import com.zunogen.shapelegends.feature.common.saveState
import com.zunogen.shapelegends.game.model.Pose
import com.zunogen.shapelegends.game.model.Rarity
import com.zunogen.shapelegends.game.procgen.Genome
import com.zunogen.shapelegends.game.procgen.ShapeData
import com.zunogen.shapelegends.game.save.Reason
import com.zunogen.shapelegends.game.save.ShapeOps
import com.zunogen.shapelegends.game.util.Num
import com.zunogen.shapelegends.game.util.localDay
import com.zunogen.shapelegends.game.util.weekKey
import com.zunogen.shapelegends.ui.components.ButtonKind
import com.zunogen.shapelegends.ui.components.Currency
import com.zunogen.shapelegends.ui.components.CurrencyIcon
import com.zunogen.shapelegends.ui.components.CurrencyPill
import com.zunogen.shapelegends.ui.components.Glow
import com.zunogen.shapelegends.ui.components.IconPaths
import com.zunogen.shapelegends.ui.components.LocalFeedback
import com.zunogen.shapelegends.ui.components.LocalToaster
import com.zunogen.shapelegends.ui.components.ScreenHeader
import com.zunogen.shapelegends.ui.components.SectionLabel
import com.zunogen.shapelegends.ui.components.ZButton
import com.zunogen.shapelegends.ui.components.ZDialog
import com.zunogen.shapelegends.ui.components.ZIcon
import com.zunogen.shapelegends.ui.components.pressable
import com.zunogen.shapelegends.ui.components.screenBackground
import com.zunogen.shapelegends.ui.fighter.PathCache
import com.zunogen.shapelegends.ui.fighter.ShapeFighter
import com.zunogen.shapelegends.ui.fighter.ShapeFighterCard
import com.zunogen.shapelegends.ui.theme.LocalReduceMotion
import com.zunogen.shapelegends.ui.theme.RussoOne
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoColors
import com.zunogen.shapelegends.ui.theme.color
import com.zunogen.shapelegends.ui.theme.frame
import com.zunogen.shapelegends.ui.theme.frameBrush
import com.zunogen.shapelegends.ui.theme.text
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val TEAL = Brush.verticalGradient(listOf(Color(0xFF14B8A6), Color(0xFF0F766E)))

/** The forge core: a glowing hexagon with orbiting sparks. */
@Composable
fun ForgeCore(modifier: Modifier, glow: Color = Color(0xFF8B5CF6), spin: Boolean = true, intensity: Float = 1f) {
    val reduce = LocalReduceMotion.current
    val t = if (spin && !reduce) rememberInfiniteTransition(label = "core").animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "r").value else 0f
    Canvas(modifier) {
        val k = size.minDimension / 300f
        val c = Offset(size.width / 2, size.height / 2)
        drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.45f * intensity), Color.Transparent), c, 140 * k), 140 * k, c)
        rotate(t, c) {
            drawCircle(glow.copy(alpha = 0.35f), 118 * k, c, style = Stroke(2 * k))
            for (i in 0 until 6) rotate(i * 60f, c) {
                val p = Offset(c.x, c.y - 118 * k)
                drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(p.x, p.y - 8 * k); lineTo(p.x + 5 * k, p.y); lineTo(p.x, p.y + 8 * k); lineTo(p.x - 5 * k, p.y); close() }, Color(0xFFFFE7A3))
            }
        }
        scale(k, k, Offset(c.x, c.y)) {
            translateHex(c)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.translateHex(c: Offset) {
    val hex = PathCache.get("M0 -56 L48 -28 L48 28 L0 56 L-48 28 L-48 -28 Z")
    val inner = PathCache.get("M0 -34 L29 -17 L29 17 L0 34 L-29 17 L-29 -17 Z")
    drawContext.transform.translate(c.x, c.y)
    drawPath(hex, Brush.linearGradient(listOf(Color(0xFF8B5CF6), Color(0xFF4C1D95)), Offset(-48f, -56f), Offset(48f, 56f)))
    drawPath(hex, Color(0xFFC4B5FD), style = Stroke(4f))
    drawPath(inner, Brush.radialGradient(listOf(Color.White, Color(0xFFFFE7A3), Color(0xFFFFC83D)), Offset.Zero, 34f))
    drawContext.transform.translate(-c.x, -c.y)
}

interface LabNav { fun back(); fun forge(); fun fusion(); fun odds(tab: String); fun reveal(count: Int); fun shape(id: Long); fun collection(); fun fusionResult(); fun cores() }

/** S50 · Shape Lab hub. */
@Composable
fun ShapeLabScreen(nav: LabNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val free = ShapeOps.freeForgeAvailable(s, app.time.localDay())
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(400f, 200f, 420f, 220f, Color(0xFF22104A)))) {
        DesignStage {
            ScreenHeader("Shape Lab", nav::back, "Back to Home", top = 10.dp) {
                CurrencyPill(Currency.Cores, s.wallet.cores, compact = false); CurrencyPill(Currency.Coins, s.wallet.coins)
            }
            Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 66.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LabCard(
                    "Forge", "Spend Forge Cores to create brand-new Shapes. Every one is unique.",
                    Brush.linearGradient(listOf(Color(0xFF2E1A5A), ZunoColors.surfaceRaised)), Color(0x998B5CF6), nav::forge, "Forge: make brand-new Shapes from Forge Cores",
                    art = { ForgeCore(Modifier.size(180.dp, 120.dp)) },
                ) {
                    if (free) Pill("FREE FORGE READY", ZunoColors.feedbackSuccess, Color(0xFF052E16))
                    Text("Legendary+ in ${b.forge.pity - s.forge.pity}", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = ZunoColors.textSecondary)
                }
                LabCard(
                    "Fusion", "Combine two Shapes. The new one inherits traits from both parents.",
                    Brush.linearGradient(listOf(Color(0xFF0E3A44), ZunoColors.surfaceRaised)), Color(0x8C5EEAD4), nav::fusion, "Fusion: combine two Shapes into a new one",
                    art = {
                        Canvas(Modifier.size(180.dp, 120.dp)) {
                            val k = size.width / 180f
                            scale(k, k, Offset.Zero) {
                                drawPath(PathCache.get("M30 88 L58 36 L86 88 Z"), Color(0xFFFF8A4C)); drawPath(PathCache.get("M30 88 L58 36 L86 88 Z"), Color(0xFF5C1608), style = Stroke(3f))
                                drawPath(PathCache.get("M96 62 A26 26 0 1 0 148 62 A26 26 0 1 0 96 62 Z"), Color(0xFF5AA9FF)); drawPath(PathCache.get("M96 62 A26 26 0 1 0 148 62 A26 26 0 1 0 96 62 Z"), Color(0xFF0A2A66), style = Stroke(3f))
                                drawPath(PathCache.get("M86 62 H96 M91 57 V67"), Color.White, style = Stroke(3f))
                            }
                        }
                    },
                ) { Pill("${Num.full(b.fusion.coinCost)} COINS PER FUSION", ZunoColors.surfaceBase, ZunoColors.brandMint, Color(0x805EEAD4)) }
            }
        }
    }
}

@Composable
private fun Pill(text: String, bg: Color, fg: Color, border: Color? = null) {
    val p = RoundedCornerShape(999.dp)
    Box(Modifier.height(24.dp).clip(p).background(bg).let { m -> border?.let { m.border(1.dp, it, p) } ?: m }.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
        Text(text, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = fg)
    }
}

@Composable
private fun RowScope.LabCard(title: String, body: String, bg: Brush, border: Color, onClick: () -> Unit, label: String, art: @Composable () -> Unit, footer: @Composable RowScope.() -> Unit) {
    val r = RoundedCornerShape(22.dp)
    Column(Modifier.weight(1f).height(276.dp).clip(r).background(bg).border(2.dp, border, r).pressable(label = label, onClick = onClick).padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        art()
        Text(title, style = TextStyle(fontFamily = RussoOne, fontSize = 26.sp, color = ZunoColors.textPrimary))
        Text(body, fontFamily = Rubik, fontSize = 13.sp, lineHeight = 19.sp, color = ZunoColors.textSoft)
        Box(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), content = footer)
    }
}

/** S51 · Forge: free daily forge, ×1 and ×10 with Cores, pity progress. */
@Composable
fun ForgeScreen(nav: LabNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val toast = LocalToaster.current
    val fx = LocalFeedback.current
    val scope = rememberCoroutineScope()
    val day = app.time.localDay()
    val free = ShapeOps.freeForgeAvailable(s, day)
    fun go(count: Int, isFree: Boolean) = scope.launch {
        if (isFree && !app.clockOk()) { toast.show(com.zunogen.shapelegends.AppContainer.CLOCK_MESSAGE); return@launch }
        val r = applyOp(app) { ShapeOps.forge(it, count, isFree, day, app.time.weekKey(), app.time.now(), b) }
        when (r) {
            null -> { fx.confirm(); app.audio.play(Cue.ForgeCharge); nav.reveal(count) }
            Reason.InventoryFull -> toast.show("Your Shape inventory is full. Recycle some Shapes or add slots in the Shop.")
            else -> toast.show("Get Forge Cores from first clears, chapter chests, quests and the Shop.")
        }
    }
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(200f, 200f, 280f, 220f, Color(0xFF3B1A8C)))) {
        DesignStage {
            ScreenHeader("Forge", nav::back, "Back to Shape Lab", top = 10.dp) {
                Row(Modifier.height(32.dp).clip(RoundedCornerShape(999.dp)).background(Color(0xD9121933)).border(1.dp, Color(0x808B5CF6), RoundedCornerShape(999.dp)).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CurrencyIcon(Currency.Cores, 16.dp)
                    Text("${Num.full(s.wallet.cores)} Forge Cores", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ZunoColors.textPrimary)
                }
            }
            ForgeCore(Modifier.offset(60.dp, 70.dp).size(300.dp, 260.dp))
            Column(Modifier.align(Alignment.TopEnd).offset((-24).dp, 64.dp).width(356.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val left = b.forge.pity - s.forge.pity
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xEB121933)).border(1.dp, Color(0x59FFC83D), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        Text("Legendary or better guaranteed", Modifier.weight(1f), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.feedbackRewardSoft)
                        Text("in $left forge${if (left == 1) "" else "s"}", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSoft)
                    }
                    com.zunogen.shapelegends.ui.components.Bar(s.forge.pity / b.forge.pity.toFloat(), Modifier.fillMaxWidth(), height = 8.dp, fill = Brush.horizontalGradient(listOf(ZunoColors.feedbackReward, ZunoColors.feedbackRewardSoft)))
                }
                ForgeButton(if (free) "FREE FORGE" else "FREE FORGE", if (free) "1 free every day" else "Used today · next at midnight", "×1", ZunoColors.feedbackSuccess, enabled = free,
                    bg = if (free) Brush.verticalGradient(listOf(Color(0xFF22C55E), Color(0xFF15803D))) else Brush.verticalGradient(listOf(ZunoColors.disabledFill, ZunoColors.disabledFill))) {
                    if (free) go(1, true) else toast.show("Your free forge refills at midnight.")
                }
                val one = b.economy.forgeCoreCost
                val ten = b.economy.forgeTenCoreCost
                CoreButton("FORGE ×1", one, s.wallet.cores) { go(1, false) }
                CoreButton("FORGE ×10", ten, s.wallet.cores) { go(10, false) }
                Row(Modifier.height(44.dp).pressable { nav.odds("forge") }.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ZIcon(IconPaths.INFO, 16.dp, stroke = ZunoColors.textLink)
                    Text("Rates and pity rules", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ZunoColors.textLink)
                }
            }
        }
    }
}

@Composable
private fun ForgeButton(title: String, sub: String, right: String, accent: Color, enabled: Boolean, bg: Brush, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(16.dp)).background(bg).pressable(label = "$title, $sub", onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = TextStyle(fontFamily = RussoOne, fontSize = 18.sp, color = if (enabled) Color.White else ZunoColors.textOnDisabled))
            Text(sub, fontFamily = Rubik, fontSize = 12.sp, color = if (enabled) Color(0xFFDCFCE7) else ZunoColors.textOnDisabled)
        }
        Text(right, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = if (enabled) Color.White else ZunoColors.textOnDisabled)
        if (accent == Color.Unspecified) Unit
    }
}

@Composable
private fun CoreButton(title: String, cost: Long, have: Long, onClick: () -> Unit) {
    val ok = have >= cost
    val r = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().height(50.dp).clip(r).background(if (ok) Brush.verticalGradient(listOf(ZunoColors.brandViolet, ZunoColors.brandIndigo)) else Brush.verticalGradient(listOf(Color(0xFF1E1530), Color(0xFF1E1530))))
            .let { if (!ok) it.border(1.dp, Color(0x99EF4444), r) else it }.pressable(label = "$title for $cost Forge Cores", onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = TextStyle(fontFamily = RussoOne, fontSize = 18.sp, color = Color.White))
            if (!ok) Text("Need ${cost - have} more Core${if (cost - have == 1L) "" else "s"}", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.feedbackDangerText)
        }
        CurrencyIcon(Currency.Cores, 18.dp)
        Text(" $cost", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = if (ok) Color.White else ZunoColors.feedbackDangerText)
    }
}

/** S52 · Forge reveal: tap the core to open; one card or a 5×2 grid. */
@Composable
fun ForgeRevealScreen(count: Int, nav: LabNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val ids = s.lastForged
    val shapes = ids.mapNotNull { s.shape(it) }.ifEmpty { return }
    val reduce = com.zunogen.shapelegends.feature.common.skipRewardAnims()
    var opened by rememberSaveable { mutableStateOf(reduce) }
    val best = shapes.maxOf { it.genome.rarity }
    val pop = remember { Animatable(if (reduce) 1f else 0.3f) }
    LaunchedEffect(opened) {
        if (opened) {
            app.audio.play(if (best >= Rarity.Epic) Cue.RevealRare else Cue.ForgeReveal)
            pop.animateTo(1f, tween(450, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)))
        }
    }
    val glow = best.frame()
    Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(glow.copy(alpha = if (opened) 0.35f else 0.25f), ZunoColors.surfaceBase)))) {
        DesignStage {
            if (!opened) {
                Box(Modifier.fillMaxSize().pressable(label = "Tap to open") { opened = true }) {
                    val pulse = rememberInfiniteTransition(label = "pulse").animateFloat(0.85f, 1.15f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "p").value
                    ForgeCore(Modifier.align(Alignment.TopCenter).padding(top = 40.dp).size(220.dp).graphicsLayer { scaleX = pulse; scaleY = pulse }, glow = glow, intensity = 1.5f)
                    Text("TAP TO OPEN", Modifier.align(Alignment.TopCenter).padding(top = 288.dp), style = TextStyle(fontFamily = RussoOne, fontSize = 20.sp, letterSpacing = 3.sp, color = ZunoColors.textPrimary))
                    Text("The glow colour hints at the rarest Shape inside", Modifier.align(Alignment.TopCenter).padding(top = 318.dp), fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSoft)
                }
                ZButton("Skip animation", { opened = true }, Modifier.offset(24.dp, 12.dp), kind = ButtonKind.Secondary, height = 40.dp, radius = 12.dp, fontSize = 13.sp)
            } else if (shapes.size == 1) {
                val sh = shapes[0]
                Canvas(Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2, 150 * density)
                    for (i in 0 until 14) rotate(i * 360f / 14, c) { drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(c.x, c.y); lineTo(c.x - 30 * density, -400f); lineTo(c.x + 30 * density, -400f); close() }, glow.copy(alpha = 0.12f)) }
                }
                Column(Modifier.align(Alignment.TopCenter).padding(top = 30.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = pop.value }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.height(26.dp).clip(RoundedCornerShape(8.dp)).background(sh.genome.rarity.frameBrush()).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Text("${sh.genome.rarity.label.uppercase()} · NEW", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 2.sp, color = if (sh.genome.rarity >= Rarity.Legendary) ZunoColors.feedbackRewardInk else Color.White)
                    }
                    ShapeFighterCard(sh.genome, 170.dp, animate = true, pose = Pose.Victory)
                }
            } else {
                Text("${shapes.size} new Shapes", Modifier.offset(24.dp, 20.dp), style = TextStyle(fontFamily = RussoOne, fontSize = 20.sp, color = ZunoColors.textPrimary))
                Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 60.dp).fillMaxWidth().graphicsLayer { alpha = pop.value }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    shapes.chunked(5).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { sh ->
                                val g = sh.genome
                                val r = RoundedCornerShape(14.dp)
                                Box(Modifier.weight(1f).height(112.dp)) {
                                    Column(Modifier.fillMaxSize().clip(r).background(if (g.rarity >= Rarity.Legendary) Brush.verticalGradient(listOf(Color(0xFF3A2A08), ZunoColors.surfaceRaised)) else Brush.verticalGradient(listOf(ZunoColors.surfaceRaised2, ZunoColors.surfaceRaised)))
                                        .border(2.dp, g.rarity.frame(), r).pressable(label = "${g.rarity.label} ${g.element.label} ${g.shapeClass.label}") { nav.shape(sh.id) }, horizontalAlignment = Alignment.CenterHorizontally) {
                                        ShapeFighter(g, 74.dp, showShadow = false)
                                        Text(g.rarity.label, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = g.rarity.text())
                                    }
                                    val discoveredBefore = s.shapes.count { it.genome.body == g.body && it.genome.element == g.element } <= 1
                                    if (discoveredBefore) Box(Modifier.align(Alignment.TopEnd).offset(4.dp, (-6).dp).clip(RoundedCornerShape(6.dp)).background(ZunoColors.feedbackAlert).padding(horizontal = 5.dp, vertical = 1.dp)) {
                                        Text("NEW", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (opened) Row(Modifier.align(Alignment.TopCenter).padding(top = 304.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ZButton("Forge again", nav::forge, Modifier.width(160.dp), fontSize = 14.sp, glow = false)
                ZButton("View Shape", { nav.shape(shapes.maxBy { it.genome.rarity.ordinal * 1_000_000L + it.power(app.balance) }.id) }, Modifier.width(140.dp), kind = ButtonKind.Secondary, fontSize = 14.sp)
                ZButton("Collection", nav::collection, Modifier.width(140.dp), kind = ButtonKind.Secondary, fontSize = 14.sp)
            }
        }
    }
    if (count == 0) Unit
}

/** S53 · Fusion: pick two parents, see exact outcome odds, fuse. */
@Composable
fun FusionScreen(nav: LabNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val toast = LocalToaster.current
    val fx = LocalFeedback.current
    val scope = rememberCoroutineScope()
    val eligible = remember(s.shapes, s.team) { sortShapes(s.shapes.filter { !it.locked && it.id !in s.team }, ShapeSort.Power, b) }
    var aId by rememberSaveable { mutableLongStateOf(eligible.getOrNull(0)?.id ?: 0) }
    var cId by rememberSaveable { mutableLongStateOf(eligible.getOrNull(1)?.id ?: 0) }
    var picking by rememberSaveable { mutableStateOf(-1) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    val a = s.shape(aId)?.takeIf { it in eligible }
    val c = s.shape(cId)?.takeIf { it in eligible && it.id != aId }
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(230f, 190f, 360f, 220f, Color(0xFF0E3A44)))) {
        DesignStage {
            ScreenHeader("Fusion", nav::back, "Back to Shape Lab", top = 10.dp) {
                Text("How fusion works", Modifier.pressable { nav.odds("fusion") }.padding(6.dp), fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ZunoColors.textLink)
                Box(Modifier.weight(1f))
                CurrencyPill(Currency.Coins, s.wallet.coins, compact = false)
            }
            Row(Modifier.offset(24.dp, 64.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ParentCard("PARENT A", a?.genome, a?.level ?: 0, false) { picking = 0 }
                ZIcon(IconPaths.PLUS, 20.dp, stroke = ZunoColors.brandMint, strokeWidth = 3f)
                ParentCard("PARENT B", c?.genome, c?.level ?: 0, true) { picking = 1 }
            }
            val panel = RoundedCornerShape(18.dp)
            Column(Modifier.align(Alignment.TopEnd).offset((-24).dp, 64.dp).width(388.dp).height(222.dp).clip(panel).background(Color(0xEB121933)).border(1.dp, Color.White.copy(alpha = 0.08f), panel)
                .padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("POSSIBLE OUTCOMES")
                if (a != null && c != null) {
                    val o = ShapeOps.odds(a.genome, c.genome, b)
                    OddsRow("Element", o.element.map { (e, p) -> Triple(e?.label ?: "Mutation", pctText(p), e?.color()) })
                    OddsRow("Class", o.shapeClass.map { (k, p) -> Triple(k?.label ?: "Mutation", pctText(p), null) })
                    OddsRow("Rarity", o.rarity.map { (r, p) -> Triple(r.label, pctText(p), null) }, rarity = o.rarity.map { it.first })
                    Text("Body shapes it can have", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        o.bodies.forEach { body ->
                            Canvas(Modifier.size(28.dp)) {
                                val k = size.width / 110f
                                scale(k, k, Offset.Zero) { drawContext.transform.translate(55f, 55f); drawPath(PathCache.get(ShapeData.BODY.getValue(body).d), Color(0xFF2A3358)); drawPath(PathCache.get(ShapeData.BODY.getValue(body).d), ZunoColors.brandMint, style = Stroke(4f)) }
                            }
                        }
                    }
                } else Text("Pick two Shapes. Locked and in-team Shapes can't be fused.", fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSoft)
            }
            Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 300.dp).fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ZIcon("M12 3 L22 20 H2 Z M12 10 V14 M12 17 V17.5", 20.dp, stroke = ZunoColors.feedbackWarning, strokeWidth = 2.2f)
                Text("Both parents are used up. The new Shape starts at Lv 1.", Modifier.weight(1f), fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSoft)
                val cost = b.fusion.coinCost
                val r = RoundedCornerShape(14.dp)
                Row(
                    Modifier.width(240.dp).height(48.dp).clip(r).background(if (a != null && c != null) TEAL else Brush.verticalGradient(listOf(ZunoColors.disabledFill, ZunoColors.disabledFill)))
                        .pressable(label = "Fuse for $cost Coins") {
                            when {
                                a == null || c == null -> toast.show("Pick two Shapes to fuse.")
                                s.wallet.coins < cost -> toast.show("Fusion costs ${Num.full(cost)} Coins. Earn more in battles.")
                                else -> confirm = true
                            }
                        },
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("FUSE", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                    CurrencyIcon(Currency.Coins, 16.dp)
                    Text(Num.full(cost), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = if (s.wallet.coins >= cost) Color.White else ZunoColors.feedbackDangerSoft)
                }
            }
        }
        if (confirm && a != null && c != null) ZDialog({ confirm = false }, width = 380.dp) {
            Text("Fuse these Shapes?", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ZunoColors.textPrimary)
            Text("Your ${a.genome.element.label} ${a.genome.shapeClass.label} and ${c.genome.element.label} ${c.genome.shapeClass.label} will be used up to make one new Shape. This costs ${Num.full(b.fusion.coinCost)} Coins.",
                fontFamily = Rubik, fontSize = 13.sp, lineHeight = 19.sp, color = ZunoColors.textSoft)
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ZButton("Cancel", { confirm = false }, Modifier.weight(1f), kind = ButtonKind.Secondary, fontSize = 14.sp)
                ZButton("Fuse", {
                    confirm = false
                    scope.launch {
                        val r = applyOp(app) { ShapeOps.fuse(it, a.id, c.id, app.time.now(), b, app.time.localDay(), app.time.weekKey()) }
                        if (r == null) { fx.claim(); nav.fusionResult() } else toast.show("These Shapes can't be fused right now.")
                    }
                }, Modifier.weight(1f), kind = ButtonKind.Success, fontSize = 14.sp, glow = false)
            }
        }
        if (picking >= 0) ZDialog({ picking = -1 }, width = 600.dp) {
            Text("Pick parent ${if (picking == 0) "A" else "B"}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ZunoColors.textPrimary)
            Text("Locked and in-team Shapes are hidden.", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
            val choices = eligible.filter { it.id != if (picking == 0) cId else aId }
            if (choices.isEmpty()) Text("No other Shapes can be fused. Forge more in the Shape Lab.", fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSoft)
            else LazyVerticalGrid(GridCells.Adaptive(84.dp), Modifier.height(240.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 6.dp)) {
                items(choices, key = { it.id }) { sh -> ShapeCardSmall(sh, false, false, sh.power(b)) { if (picking == 0) aId = sh.id else cId = sh.id; picking = -1 } }
            }
        }
    }
}

private fun pctText(p: Double) = "${Math.round(p * 100)}%"

@Composable
private fun ParentCard(label: String, g: Genome?, level: Int, flip: Boolean, onChange: () -> Unit) {
    val r = RoundedCornerShape(18.dp)
    Column(Modifier.width(170.dp).height(222.dp).clip(r).background(ZunoColors.surfaceRaised).border(2.dp, g?.rarity?.frame() ?: Color.White.copy(alpha = 0.2f), r).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 2.sp, color = ZunoColors.textSecondary)
        if (g != null) {
            ShapeFighter(g, 96.dp, flip = flip, showShadow = false)
            Text(g.name, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ZunoColors.textPrimary)
            Text("${g.rarity.label} ${g.element.label} · Lv $level", fontFamily = Rubik, fontSize = 11.sp, color = g.rarity.text(), maxLines = 1)
        } else {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { ZIcon(IconPaths.PLUS, 28.dp, stroke = ZunoColors.textLabel) }
        }
        Box(Modifier.weight(1f))
        ZButton("Change", onChange, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary, height = 34.dp, radius = 10.dp, fontSize = 12.sp)
    }
}

@Composable
private fun OddsRow(label: String, opts: List<Triple<String, String, Color?>>, rarity: List<Rarity>? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, Modifier.width(56.dp), fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
        opts.forEachIndexed { i, (name, pct, color) ->
            val r = RoundedCornerShape(999.dp)
            val rr = rarity?.getOrNull(i)
            Box(Modifier.height(26.dp).clip(r).background(color ?: if (name == "Mutation") ZunoColors.surfaceBase else ZunoColors.surfaceRaised2)
                .border(1.dp, rr?.frame() ?: Color.White.copy(alpha = if (name == "Mutation") 0.2f else 0.16f), r).padding(horizontal = 9.dp), contentAlignment = Alignment.Center) {
                Text("$name $pct", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (color != null) ZunoColors.surfaceBase else rr?.text() ?: ZunoColors.textSoft)
            }
        }
    }
}

/** S54 · Fusion result: the child and where each trait came from. */
@Composable
fun FusionResultScreen(nav: LabNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val child = s.shape(s.lastFused) ?: return
    val parents = s.lastFusedParents
    val skip = com.zunogen.shapelegends.feature.common.skipRewardAnims()
    val pop = remember { Animatable(if (skip) 1f else 0.4f) }
    LaunchedEffect(Unit) { app.audio.play(if (child.genome.rarity >= Rarity.Epic) Cue.RevealRare else Cue.ForgeReveal); pop.animateTo(1f, tween(450, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))) }
    val g = child.genome
    fun from(pick: (Genome) -> Any?): String {
        val v = pick(g)
        val a = parents.getOrNull(0)?.let(pick); val c = parents.getOrNull(1)?.let(pick)
        return when { v == a && v == c -> "both"; v == a -> "parent A"; v == c -> "parent B"; else -> "mutation" }
    }
    val traits = listOf(
        "Element" to (g.element.label to from { it.element }), "Class" to (g.shapeClass.label to from { it.shapeClass }),
        "Rarity" to (g.rarity.label to if (parents.any { it.rarity == g.rarity }) "top parent" else "upgrade"),
        "Body" to (g.body.replaceFirstChar { it.uppercase() } to from { it.body }),
        "Eyes" to (g.eyesName.replaceFirstChar { it.uppercase() } to from { it.eyes }),
    )
    Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF22104A), ZunoColors.surfaceBase)))) {
        DesignStage {
            parents.getOrNull(0)?.let { ShapeFighter(it, 64.dp, Modifier.offset(38.dp, 66.dp).graphicsLayer { alpha = 0.55f }, showShadow = false) }
            parents.getOrNull(1)?.let { ShapeFighter(it, 64.dp, Modifier.offset(38.dp, 206.dp).graphicsLayer { alpha = 0.55f }, showShadow = false) }
            Canvas(Modifier.fillMaxSize()) {
                val k = density
                scale(k, k, Offset.Zero) {
                    drawPath(PathCache.get("M110 110 Q170 110 210 150 M110 250 Q170 250 210 200"), ZunoColors.brandMint.copy(alpha = 0.5f), style = Stroke(3f))
                }
            }
            Column(Modifier.offset(215.dp, 44.dp).width(170.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = pop.value }, horizontalAlignment = Alignment.CenterHorizontally) {
                ShapeFighterCard(g, 170.dp, animate = true, pose = Pose.Victory)
            }
            Column(Modifier.align(Alignment.TopEnd).offset((-24).dp, 20.dp).width(356.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xEB121933)).border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel("TRAITS INHERITED")
                traits.forEach { (k, v) ->
                    Row(Modifier.fillMaxWidth().height(30.dp).clip(RoundedCornerShape(8.dp)).background(ZunoColors.surfaceSunken).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(k, Modifier.width(64.dp), fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSecondary)
                        Text(v.first, Modifier.weight(1f), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.textPrimary)
                        Text("from ${v.second}", fontFamily = Rubik, fontSize = 12.sp, color = if (v.second == "mutation" || v.second == "upgrade") ZunoColors.feedbackRewardSoft else ZunoColors.brandMint)
                    }
                }
            }
            Row(Modifier.align(Alignment.TopEnd).offset((-24).dp, 304.dp).width(356.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ZButton("Fuse again", nav::fusion, Modifier.weight(1.1f), kind = ButtonKind.Success, fontSize = 14.sp, glow = false)
                ZButton("View Shape", { nav.shape(child.id) }, Modifier.weight(1f), kind = ButtonKind.Secondary, fontSize = 14.sp)
                ZButton("Collection", nav::collection, Modifier.weight(0.95f), kind = ButtonKind.Secondary, fontSize = 14.sp)
            }
        }
    }
}

/** S55 · Odds: Forge rates (read from the same config the Forge uses) and Fusion rules. */
@Composable
fun OddsScreen(tab0: String, onBack: () -> Unit) {
    val app = LocalApp.current
    val b = app.balance
    var tab by rememberSaveable { mutableStateOf(tab0) }
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(400f, 160f, 420f, 220f, Color(0xFF1E1A52)))) {
        DesignStage {
            ScreenHeader("Rates and rules", onBack, "Back", top = 10.dp) {
                Row(Modifier.clip(RoundedCornerShape(12.dp)).background(ZunoColors.surfaceBase).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("forge" to "Forge", "fusion" to "Fusion").forEach { (k, label) ->
                        val on = tab == k
                        Box(Modifier.height(36.dp).clip(RoundedCornerShape(10.dp)).background(if (on) ZunoColors.brandIndigo else Color.Transparent).pressable(role = Role.Tab) { tab = k }.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                            Text(label, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (on) Color.White else ZunoColors.textSoft)
                        }
                    }
                }
            }
            val panel = RoundedCornerShape(18.dp)
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 66.dp).fillMaxWidth().clip(panel).background(Color(0xEB121933)).border(1.dp, Color.White.copy(alpha = 0.08f), panel).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (tab == "forge") {
                    SectionLabel("CHANCE PER SHAPE")
                    val total = b.forge.rates.sum()
                    Rarity.entries.forEachIndexed { i, r ->
                        val p = b.forge.rates[i] / total
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(r.label, Modifier.width(90.dp), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = r.text())
                            com.zunogen.shapelegends.ui.components.Bar((b.forge.rates[i] / b.forge.rates.max()).toFloat(), r.text(), Modifier.weight(1f), height = 10.dp)
                            Text(if (p >= 0.1) "${Math.round(p * 100)}%" else String.format(java.util.Locale.US, "%.1f%%", p * 100), Modifier.width(56.dp), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ZunoColors.textPrimary, textAlign = TextAlign.End)
                        }
                    }
                    Text("Pity: if ${b.forge.pity - 1} forges in a row give nothing rarer than Epic, the next one is at least Legendary. The counter resets when you get a Legendary or better.",
                        fontFamily = Rubik, fontSize = 13.sp, lineHeight = 19.sp, color = ZunoColors.textSoft)
                    Text("${b.forge.freePerDay} free forge every day. Element, class and looks are random and equally likely.", fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSecondary)
                } else {
                    SectionLabel("HOW FUSION WORKS")
                    listOf(
                        "Element and class: each comes from parent A or B (${pctText((1 - b.fusion.mutationChance) / 2)} each), or mutates (${pctText(b.fusion.mutationChance)}).",
                        "Looks (body, eyes, mouth, limbs, head, back, weapon, palette): each is inherited from one parent with a ${pctText(b.fusion.mutationChance)} mutation chance.",
                        "Rarity: the higher parent's rarity. Two parents of the same rarity have a ${pctText(b.fusion.sameRarityUpChance)} chance to go one rarity up.",
                        "Both parents are used up. The new Shape starts at Lv 1 with half the higher parent's stars.",
                        "Locked Shapes and Shapes in your team can't be fused. Each fusion costs ${Num.full(b.fusion.coinCost)} Coins.",
                    ).forEach { line ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ZIcon(IconPaths.CHECK, 16.dp, stroke = ZunoColors.brandMint, strokeWidth = 3f)
                            Text(line, fontFamily = Rubik, fontSize = 13.sp, lineHeight = 19.sp, color = ZunoColors.textSoft)
                        }
                    }
                }
            }
        }
    }
}
