package com.zunogen.shapelegends.feature.campaign

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.LocalApp
import com.zunogen.shapelegends.feature.common.DesignStage
import com.zunogen.shapelegends.feature.common.Derived
import com.zunogen.shapelegends.feature.common.items
import com.zunogen.shapelegends.feature.common.saveState
import com.zunogen.shapelegends.game.content.Biomes
import com.zunogen.shapelegends.game.content.StageGenerator
import com.zunogen.shapelegends.game.model.Element
import com.zunogen.shapelegends.game.model.Rarity
import com.zunogen.shapelegends.game.model.ShapeClass
import com.zunogen.shapelegends.game.procgen.GenomeGenerator
import com.zunogen.shapelegends.game.procgen.SplitMix64
import com.zunogen.shapelegends.game.save.GameLogic
import com.zunogen.shapelegends.game.util.Num
import com.zunogen.shapelegends.game.util.localDay
import com.zunogen.shapelegends.game.util.weekKey
import com.zunogen.shapelegends.ui.components.ButtonKind
import com.zunogen.shapelegends.ui.components.Glow
import com.zunogen.shapelegends.ui.components.IconPaths
import com.zunogen.shapelegends.ui.components.LocalFeedback
import com.zunogen.shapelegends.ui.components.LocalToaster
import com.zunogen.shapelegends.ui.components.RewardTile
import com.zunogen.shapelegends.ui.components.ScreenHeader
import com.zunogen.shapelegends.ui.components.SectionLabel
import com.zunogen.shapelegends.ui.components.StarRow
import com.zunogen.shapelegends.ui.components.StarTotal
import com.zunogen.shapelegends.ui.components.Tag
import com.zunogen.shapelegends.ui.components.ZButton
import com.zunogen.shapelegends.ui.components.ZIcon
import com.zunogen.shapelegends.ui.components.pressable
import com.zunogen.shapelegends.ui.components.screenBackground
import com.zunogen.shapelegends.ui.fighter.PathCache
import com.zunogen.shapelegends.ui.fighter.ShapeFighter
import com.zunogen.shapelegends.ui.theme.LocalReduceMotion
import com.zunogen.shapelegends.ui.theme.RussoOne
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoColors
import com.zunogen.shapelegends.ui.theme.color
import com.zunogen.shapelegends.ui.theme.frame
import kotlinx.coroutines.launch

private fun argb(v: Long) = Color(v.toInt())

/** The chapter's boss genome, as shown on maps (silhouetted until the chapter opens). */
fun bossGenome(chapter: Long, salt: Long): com.zunogen.shapelegends.game.procgen.Genome =
    GenomeGenerator.generate(SplitMix64.seedFor(salt, "boss-look", chapter, 1) ushr 32, Biomes.chapterElement(chapter, salt), ShapeClass.Guardian, if (chapter >= 9) Rarity.Mythic else Rarity.Legendary)

/** S20 · Campaign world map: an endless rail of chapters. */
@Composable
fun WorldMapScreen(onBack: () -> Unit, onChapter: (Long) -> Unit, onContinue: (Long) -> Unit) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val toast = LocalToaster.current
    val per = b.campaign.stagesPerChapter
    val current = s.campaign.next / per
    // Show every opened chapter plus the next three locked ones; the rail never ends.
    val count = (current + 4).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    val totalStars = s.campaign.totalStars
    val maxStars = (current + 1) * per * 3
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (current - 1).coerceAtLeast(0).toInt())
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(400f, 200f, 380f, 200f, Color(0xFF1A1F48)))) {
        DesignStage {
            ScreenHeader("Campaign", onBack, "Back to Home") { StarTotal("${Num.full(totalStars)} / ${Num.full(maxStars)}") }
            LazyRow(
                Modifier.padding(top = 66.dp).fillMaxWidth().height(244.dp), state = listState,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 24.dp, end = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(count + 1, key = { it }) { i ->
                    if (i == count) {
                        val shape = RoundedCornerShape(18.dp)
                        Column(
                            Modifier.width(180.dp).height(232.dp).clip(shape).border(1.dp, Color(0x665EEAD4), shape).padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                        ) {
                            Text("∞", style = TextStyle(fontFamily = RussoOne, fontSize = 40.sp, color = ZunoColors.brandMint))
                            Text("New chapters are generated forever, each with its own biome and boss.", fontFamily = Rubik, fontSize = 13.sp, lineHeight = 18.sp, color = ZunoColors.textSoft, textAlign = TextAlign.Center)
                        }
                    } else {
                        val ch = i.toLong()
                        ChapterCard(ch, s, current, onOpen = { onChapter(ch) }, onLocked = { toast.show("Chapter ${ch + 1} opens after you clear stage $ch-$per.") })
                    }
                }
            }
            Row(
                Modifier.align(Alignment.TopStart).padding(start = 24.dp, end = 24.dp, top = 312.dp).fillMaxWidth().height(40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Swipe for more chapters · Clear stage 10 of a chapter to open the next", Modifier.weight(1f), fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                ZButton("Continue · Stage ${Derived.stageLabel(s.campaign.next, b)}", { onContinue(s.campaign.next) }, height = 40.dp, radius = 12.dp, fontSize = 14.sp, glow = false,
                    leading = { ZIcon(IconPaths.PLAY, 14.dp, fill = Color.White) })
            }
        }
    }
}

@Composable
private fun ChapterCard(ch: Long, s: com.zunogen.shapelegends.game.save.SaveState, current: Long, onOpen: () -> Unit, onLocked: () -> Unit) {
    val app = LocalApp.current
    val per = app.balance.campaign.stagesPerChapter
    val open = ch <= current
    val done = ch < current
    val element = remember(ch) { Biomes.chapterElement(ch, s.installSalt) }
    val biome = remember(ch) { Biomes.of(element) }
    val name = remember(ch) { Biomes.chapterName(ch, s.installSalt) }
    val boss = remember(ch) { bossGenome(ch, s.installSalt) }
    val stars = s.campaign.starsIn(ch, per)
    val shape = RoundedCornerShape(18.dp)
    val border = if (ch == current) ZunoColors.brandEnergy else Color.White.copy(alpha = 0.12f)
    Column(
        Modifier.width(200.dp).height(232.dp)
            .let { if (ch == current) it.shadow(14.dp, shape, ambientColor = ZunoColors.brandEnergy, spotColor = ZunoColors.brandEnergy) else it }
            .clip(shape).background(if (open) ZunoColors.surfaceRaised else ZunoColors.surfaceSunken)
            .border(if (open) 2.dp else 1.dp, if (open) border else Color.White.copy(alpha = 0.22f), shape)
            .pressable(label = if (open) "Chapter ${ch + 1}, $name, $stars of ${per * 3} stars" else "Chapter ${ch + 1}, $name, locked") { if (open) onOpen() else onLocked() },
    ) {
        Box(Modifier.fillMaxWidth().height(118.dp).background(if (open) Brush.verticalGradient(listOf(argb(biome.sky1), argb(biome.sky2))) else Brush.verticalGradient(listOf(Color(0xFF161D3A), Color(0xFF1E2650))))) {
            Canvas(Modifier.fillMaxSize()) {
                val k = size.width / 196f
                scale(k, k, Offset.Zero) {
                    if (open) drawCircle(Color.White.copy(alpha = 0.25f), 16f, Offset(150f, 34f))
                    drawPath(PathCache.get("M0 84 L30 56 L52 74 L82 40 L110 70 L140 50 L170 76 L196 58 L196 118 L0 118 Z"), if (open) argb(biome.silhouette) else ZunoColors.surfaceRaised)
                }
            }
            ShapeFighter(boss, 70.dp, Modifier.align(Alignment.BottomEnd).padding(end = 6.dp).offset(y = 2.dp), flip = true, silhouette = !open, showShadow = false)
            if (ch == current) Tag("CURRENT", ZunoColors.brandEnergy, ZunoColors.surfaceBase, Modifier.padding(8.dp), fontSize = 11.sp)
            if (done) Tag("CLEARED", ZunoColors.feedbackSuccess, Color(0xFF052E16), Modifier.padding(8.dp), fontSize = 11.sp)
            if (!open) Box(Modifier.align(Alignment.TopCenter).padding(top = 40.dp).size(36.dp).clip(RoundedCornerShape(999.dp)).background(Color(0xD90B1020)), contentAlignment = Alignment.Center) {
                ZIcon(IconPaths.LOCK, 18.dp, stroke = ZunoColors.textSoft)
            }
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("CHAPTER ${ch + 1}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 2.sp, color = ZunoColors.textSecondary)
            Text(name, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = if (open) ZunoColors.textPrimary else ZunoColors.textSoft, maxLines = 1)
            if (open) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.zunogen.shapelegends.ui.components.Bar(stars / (per * 3f), ZunoColors.feedbackReward, Modifier.weight(1f))
                    Text("$stars / ${per * 3}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.feedbackRewardSoft)
                }
            }
            val cleared = if (done) per else (s.campaign.next - ch * per).toInt().coerceIn(0, per)
            val sub = when {
                done && stars == per * 3 -> "$per / $per stages · all stars"
                done -> "$per / $per stages"
                open -> "$cleared / $per stages · next: ${Derived.stageLabel(s.campaign.next, app.balance)}"
                ch == current + 1 -> "Clear stage ${ch}-$per to open"
                else -> "Locked"
            }
            Text(sub, fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary, maxLines = 1)
        }
    }
}

/** Node centres on the chapter map (design S21). */
private val NODES = listOf(70f to 236f, 145f to 166f, 220f to 236f, 295f to 166f, 370f to 236f, 445f to 166f, 520f to 236f, 595f to 166f, 668f to 236f, 736f to 160f)

/** S21 · Chapter map: ten stages on a path, boss at the end, star chests. */
@Composable
fun ChapterMapScreen(chapter: Long, onBack: () -> Unit, onStage: (Long) -> Unit, onBossPreview: (Long) -> Unit) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val toast = LocalToaster.current
    val fx = LocalFeedback.current
    val scope = rememberCoroutineScope()
    val per = b.campaign.stagesPerChapter
    val element = remember(chapter) { Biomes.chapterElement(chapter, s.installSalt) }
    val biome = remember(chapter) { Biomes.of(element) }
    val name = remember(chapter) { Biomes.chapterName(chapter, s.installSalt) }
    val boss = remember(chapter) { bossGenome(chapter, s.installSalt) }
    val start = chapter * per
    val stars = s.campaign.starsIn(chapter, per)
    val currentIdx = (s.campaign.next - start).toInt()
    val beat = if (LocalReduceMotion.current) 0f else rememberInfiniteTransition(label = "beat").animateFloat(0f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Restart), label = "b").value
    Box(Modifier.fillMaxSize().screenBackground(Color(0xFF0B0812), Glow(400f, 220f, 520f, 240f, argb(biome.silhouette).copy(alpha = 0.9f)))) {
        DesignStage {
            Canvas(Modifier.fillMaxSize()) {
                val k = density
                scale(k, k, Offset.Zero) {
                    drawPath(PathCache.get("M0 120 L70 90 L130 112 L210 78 L300 110 L380 84 L470 112 L560 80 L650 108 L740 86 L800 100 L800 0 L0 0 Z"), Color.Black.copy(alpha = 0.35f))
                    val cur = currentIdx.coerceIn(0, per)
                    val done = androidx.compose.ui.graphics.Path().apply { NODES.take(cur + 1).forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x, y) else lineTo(x, y) } }
                    val todo = androidx.compose.ui.graphics.Path().apply { NODES.drop(cur.coerceAtMost(per - 1)).forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x, y) else lineTo(x, y) } }
                    drawPath(todo, Color.White.copy(alpha = 0.25f), style = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 10f))))
                    if (cur > 0) drawPath(done, ZunoColors.feedbackReward.copy(alpha = 0.85f), style = Stroke(6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
            ScreenHeader(name, onBack, "Back to chapters", overline = "CHAPTER ${chapter + 1} · ${element.label.uppercase()}", overlineColor = element.color().copy(alpha = 0.9f), titleSize = 20.sp) {
                StarTotal("$stars / ${per * 3}")
            }
            NODES.forEachIndexed { i, (cx, cy) ->
                val idx = start + i
                val isBoss = i == per - 1
                val cleared = idx < s.campaign.next
                val cur = idx == s.campaign.next
                val size = if (isBoss) 72f else if (cur) 64f else 52f
                val st = s.campaign.stars[idx] ?: 0
                Column(Modifier.offset((cx - size / 2).dp, (cy - size / 2).dp).width(size.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    val circle = RoundedCornerShape(999.dp)
                    val label = Derived.stageLabel(idx, b)
                    if (cleared || cur) {
                        Box(
                            Modifier.size(size.dp)
                                .let { m -> if (cur) m.border((3 + 9 * beat).dp, ZunoColors.brandEnergy.copy(alpha = 0.75f * (1 - beat)), circle) else m }
                                .clip(circle)
                                .background(if (cur) Brush.radialGradient(listOf(Color(0xFF8B5CF6), ZunoColors.brandIndigo)) else Brush.linearGradient(listOf(argb(biome.silhouette), argb(biome.silhouette))))
                                .border(3.dp, if (cur) ZunoColors.brandEnergy else ZunoColors.feedbackReward, circle)
                                .pressable(label = if (cur) "Stage $label, next battle" else "Stage $label, cleared with $st stars") { if (isBoss && cur) onBossPreview(idx) else onStage(idx) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isBoss) ShapeFighter(boss, 66.dp, Modifier.requiredSize(66.dp, 72.6.dp).offset(y = 6.dp), flip = true, showShadow = false)
                            else Text(label, style = TextStyle(fontFamily = RussoOne, fontSize = if (cur) 17.sp else 14.sp, color = if (cur) Color.White else ZunoColors.feedbackRewardSoft))
                        }
                    } else {
                        Box(
                            Modifier.size(size.dp).clip(circle).background(Color(0xFF1A1024)).border(2.dp, Color.White.copy(alpha = 0.3f), circle)
                                .pressable(label = if (isBoss) "Boss stage $label, locked" else "Stage $label, locked") {
                                    toast.show(if (isBoss) "Clear ${Derived.stageLabel(s.campaign.next, b)} to ${Derived.stageLabel(idx - 1, b)} to face the boss." else "Clear stage ${Derived.stageLabel(idx - 1, b)} first.")
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isBoss) ShapeFighter(boss, 66.dp, Modifier.requiredSize(66.dp, 72.6.dp).offset(y = 6.dp), flip = true, silhouette = true, showShadow = false)
                            else Text(label, style = TextStyle(fontFamily = RussoOne, fontSize = 14.sp, color = ZunoColors.textSecondary))
                        }
                    }
                    if (!cur && !isBoss) StarRow(if (cleared) st else 0, 3, 14.dp)
                    if (isBoss) Text("BOSS", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp, color = Color(0xFFFFB48F))
                }
            }
            // Chapter chests.
            val shape = RoundedCornerShape(14.dp)
            Row(
                Modifier.align(Alignment.TopStart).padding(start = 24.dp, end = 24.dp, top = 300.dp).fillMaxWidth().height(48.dp)
                    .clip(shape).background(Color(0xCC0B1020)).border(1.dp, Color.White.copy(alpha = 0.1f), shape).padding(start = 14.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("Chapter chests", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ZunoColors.textPrimary)
                com.zunogen.shapelegends.ui.components.Bar(stars / (per * 3f), ZunoColors.feedbackReward, Modifier.weight(1f), height = 8.dp)
                b.campaign.chapterChestStars.forEach { th ->
                    val claimed = "$chapter:$th" in s.campaign.chests
                    val ready = stars >= th && !claimed
                    val cs = RoundedCornerShape(10.dp)
                    Row(
                        Modifier.height(36.dp).clip(cs).background(if (ready) Color(0xFF3A2A08) else ZunoColors.surfaceRaised)
                            .border(1.dp, if (ready) ZunoColors.feedbackReward else Color.White.copy(alpha = 0.14f), cs)
                            .pressable(label = if (claimed) "$th star chest claimed" else if (ready) "Claim $th star chest" else "$th star chest, ${th - stars} more stars needed") {
                                when {
                                    ready -> {
                                        fx.claim()
                                        val r = StageGenerator.chestReward(chapter, th, b)
                                        scope.launch { app.store.claim("chest:$chapter:$th") { GameLogic.claimChapterChest(it, chapter, th, b) } }
                                        toast.show(r.items().joinToString(" and ") { (c, n) -> "+${Num.full(n)} ${c.label}" } + " added.")
                                    }
                                    claimed -> toast.show("Already claimed.")
                                    else -> toast.show("Earn ${th - stars} more stars in this chapter to open it.")
                                }
                            }.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ZIcon(com.zunogen.shapelegends.ui.components.IconSpec(listOf(
                            com.zunogen.shapelegends.ui.components.IconPart("M3 10 H21 V20 H3 Z M3 10 L5 5 H19 L21 10", fill = if (ready) ZunoColors.feedbackReward else if (claimed) ZunoColors.textDisabled else ZunoColors.textLabel, stroke = ZunoColors.feedbackRewardInk, strokeWidth = 1.4f),
                            com.zunogen.shapelegends.ui.components.IconPart("M10 10 H14 V14 H10 Z", fill = ZunoColors.feedbackRewardInk),
                        )), 18.dp)
                        Text(if (claimed) "$th ★ claimed" else if (ready) "$th ★ Claim" else "$th ★", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                            color = if (ready) ZunoColors.feedbackRewardSoft else ZunoColors.textSecondary)
                    }
                }
                val bs = RoundedCornerShape(10.dp)
                Box(
                    Modifier.height(36.dp).clip(bs).background(Color(0xFF2A0D1C)).border(1.dp, Color(0x99FF8A4C), bs)
                        .pressable { onBossPreview(start + per - 1) }.padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Boss preview", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFFFFB48F)) }
            }
        }
    }
}

