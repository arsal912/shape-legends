package com.zunogen.shapelegends.feature.shapes

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.LocalApp
import com.zunogen.shapelegends.audio.Cue
import com.zunogen.shapelegends.feature.common.DesignStage
import com.zunogen.shapelegends.feature.common.saveState
import com.zunogen.shapelegends.game.model.Formulas
import com.zunogen.shapelegends.game.model.Pose
import com.zunogen.shapelegends.game.procgen.ShapeData
import com.zunogen.shapelegends.game.save.OpResult
import com.zunogen.shapelegends.game.save.Reason
import com.zunogen.shapelegends.game.save.SaveState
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
import com.zunogen.shapelegends.ui.components.ZButton
import com.zunogen.shapelegends.ui.components.ZIcon
import com.zunogen.shapelegends.ui.components.pressable
import com.zunogen.shapelegends.ui.components.screenBackground
import com.zunogen.shapelegends.ui.fighter.ShapeFighter
import com.zunogen.shapelegends.ui.theme.LocalReduceMotion
import com.zunogen.shapelegends.ui.theme.RussoOne
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoColors
import com.zunogen.shapelegends.ui.theme.color
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PANEL = RoundedCornerShape(18.dp)

/** Runs a Shape operation, saving the result or returning the refusal reason. */
suspend fun applyOp(app: com.zunogen.shapelegends.AppContainer, op: (SaveState) -> OpResult): Reason? {
    var reason: Reason? = null
    app.store.update { s -> when (val r = op(s)) { is OpResult.Ok -> r.state; is OpResult.Refused -> { reason = r.reason; s } } }
    return reason
}

@Composable
private fun victoryPulse(trigger: Int): Pose {
    var on by remember { mutableStateOf(false) }
    LaunchedEffect(trigger) { if (trigger > 0) { on = true; delay(900); on = false } }
    return if (on) Pose.Victory else Pose.Idle
}

/** S42 · Level up a Shape with Coins (+1, +10, Max). */
@Composable
fun ShapeLevelUpScreen(id: Long, onBack: () -> Unit, onAscend: () -> Unit, onCoins: () -> Unit) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val toast = LocalToaster.current
    val fx = LocalFeedback.current
    val scope = rememberCoroutineScope()
    val sh = s.shape(id) ?: return
    var amt by rememberSaveable { mutableIntStateOf(1) } // 1, 10, or 0 = Max
    var bump by remember { mutableIntStateOf(0) }
    val pose = victoryPulse(bump)
    val cap = sh.levelCap(b)
    val room = cap - sh.level
    val affordable = ShapeOps.affordableLevels(sh, s.wallet.coins, b)
    val n = when (amt) { 0 -> maxOf(1, affordable).coerceAtMost(maxOf(1, room)); else -> amt.coerceAtMost(maxOf(1, room)) }
    val cost = Formulas.levelCost(sh.level, n, b)
    val ok = cost <= s.wallet.coins && room > 0
    val now = sh.stats(b)
    val next = Formulas.stats(sh.genome, sh.level + n, sh.stars, b)
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(170f, 210f, 240f, 220f, Color(0xFF15334A)))) {
        DesignStage {
            ScreenHeader("Level up", onBack, "Back to Shape", top = 10.dp) { CurrencyPill(Currency.Coins, s.wallet.coins, compact = false) }
            ShapeFighter(sh.genome, 150.dp, Modifier.offset(95.dp, 110.dp), pose = pose, animate = true, skin = sh.skin)
            Column(Modifier.offset(24.dp, 64.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(sh.genome.name, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, color = ZunoColors.textPrimary)
                Text("Level cap $cap at ${sh.stars}★", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
            }
            Column(
                Modifier.align(Alignment.TopEnd).offset((-24).dp, 64.dp).width(446.dp).height(284.dp).clip(PANEL).background(Color(0xEB121933)).border(1.dp, Color.White.copy(alpha = 0.08f), PANEL)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (room <= 0) {
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
                        Text("Level cap reached", style = TextStyle(fontFamily = RussoOne, fontSize = 26.sp, color = ZunoColors.feedbackReward))
                        Text("Lv $cap is the most a ${sh.stars}★ Shape can reach. Ascend to ${sh.stars + 1}★ to raise the cap to ${Formulas.levelCap(sh.stars + 1, b)}.",
                            Modifier.width(340.dp), fontFamily = Rubik, fontSize = 14.sp, lineHeight = 20.sp, color = ZunoColors.textSoft, textAlign = TextAlign.Center)
                        ZButton("Go to Ascend", onAscend, Modifier.width(220.dp), kind = ButtonKind.Reward, glow = false)
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(buildAnnotatedString {
                            append("Lv ${sh.level} ")
                            withStyle(SpanStyle(color = ZunoColors.brandMint)) { append("→ ${sh.level + n}") }
                        }, Modifier.weight(1f), style = TextStyle(fontFamily = RussoOne, fontSize = 28.sp, color = ZunoColors.textPrimary))
                        Row(Modifier.clip(RoundedCornerShape(12.dp)).background(ZunoColors.surfaceBase).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(1 to "+1", 10 to "+10", 0 to "Max").forEach { (v, label) ->
                                val on = amt == v
                                Box(Modifier.width(56.dp).height(36.dp).clip(RoundedCornerShape(10.dp)).background(if (on) ZunoColors.brandIndigo else Color.Transparent)
                                    .pressable(role = Role.RadioButton, label = "$label levels") { amt = v }, contentAlignment = Alignment.Center) {
                                    Text(label, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (on) Color.White else ZunoColors.textSoft)
                                }
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(Triple("HP", now.hp, next.hp), Triple("ATK", now.atk, next.atk), Triple("DEF", now.def, next.def)).forEach { (k, a, c) ->
                            Row(Modifier.fillMaxWidth().height(26.dp).clip(RoundedCornerShape(8.dp)).background(ZunoColors.surfaceSunken).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(k, Modifier.width(60.dp), fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSecondary)
                                Text(Num.compact(a), Modifier.width(70.dp), fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textPrimary, textAlign = TextAlign.End)
                                Text("→", Modifier.width(30.dp), fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textDisabled, textAlign = TextAlign.Center)
                                Text(Num.compact(c), Modifier.weight(1f), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.textPrimary)
                                Text("+${Num.compact(c - a)}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.feedbackSuccessSoft)
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Cost", fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSecondary)
                        CurrencyIcon(Currency.Coins)
                        Text(Num.full(cost), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = if (ok) ZunoColors.feedbackRewardSoft else ZunoColors.feedbackDangerText)
                        Box(Modifier.weight(1f))
                        Text(if (ok) "You have ${Num.full(s.wallet.coins)}" else "You have ${Num.full(s.wallet.coins)} · need ${Num.full(cost - s.wallet.coins)} more",
                            fontFamily = Rubik, fontSize = 12.sp, color = if (ok) ZunoColors.textSecondary else ZunoColors.feedbackDangerText)
                    }
                    if (ok) ZButton("LEVEL UP", {
                        scope.launch {
                            val r = applyOp(app) { ShapeOps.levelUp(it, id, n, b, app.time.localDay(), app.time.weekKey()) }
                            if (r == null) { fx.claim(); app.audio.play(Cue.LevelUp); bump++; amt = 1; toast.show("Reached Lv ${sh.level + n}!") }
                        }
                    }, Modifier.fillMaxWidth(), height = 48.dp, fontSize = 18.sp, display = true, glow = false)
                    else ZButton("Not enough Coins · Get more", onCoins, Modifier.fillMaxWidth(), kind = ButtonKind.Danger, height = 48.dp, fontSize = 15.sp)
                }
            }
        }
    }
}

/** S43 · Ascend: spend Essence for a star, a higher level cap and stronger stats. */
@Composable
fun AscendScreen(id: Long, onBack: () -> Unit, onRecycle: () -> Unit) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val fx = LocalFeedback.current
    val scope = rememberCoroutineScope()
    val sh = s.shape(id) ?: return
    var revealed by rememberSaveable { mutableStateOf(false) }
    val cost = Formulas.ascendCost(sh.stars, b)
    val ok = s.wallet.essence >= cost
    val stamp = remember { Animatable(1f) }
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(190f, 200f, 260f, 240f, Color(0xFF3A2A08)))) {
        DesignStage {
            ScreenHeader("Ascend", onBack, "Back to Shape", top = 10.dp) { CurrencyPill(Currency.Essence, s.wallet.essence, compact = false) }
            Row(Modifier.offset(60.dp, 62.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val shown = if (sh.stars < 5) 5 else sh.stars.coerceAtMost(5)
                repeat(shown) { i ->
                    val have = i < sh.stars; val nextStar = i == sh.stars
                    ZIcon(com.zunogen.shapelegends.ui.components.IconSpec(listOf(com.zunogen.shapelegends.ui.components.IconPart(IconPaths.STAR,
                        fill = if (have) ZunoColors.feedbackReward else if (nextStar) Color(0x40FFC83D) else Color.White.copy(alpha = 0.12f),
                        stroke = if (have || nextStar) ZunoColors.feedbackReward else Color.White.copy(alpha = 0.2f), strokeWidth = 1.4f))), 38.dp)
                }
            }
            ShapeFighter(sh.genome, 160.dp, Modifier.offset(110.dp, 118.dp), pose = if (revealed) Pose.Victory else Pose.Idle, animate = true, skin = sh.skin)
            Row(Modifier.offset(24.dp, 304.dp).width(330.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StarsDisplay(12, 12.dp)
                Text("Stars keep going past 5 with no limit. After 5★ they show as a count.", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
            }
            Column(
                Modifier.align(Alignment.TopEnd).offset((-24).dp, 64.dp).width(406.dp).height(284.dp).clip(PANEL).background(Color(0xEB121933)).border(1.dp, Color(0x4DFFC83D), PANEL)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(buildAnnotatedString { append("${sh.stars}★ "); withStyle(SpanStyle(color = ZunoColors.feedbackReward)) { append("→ ${sh.stars + 1}★") } },
                    style = TextStyle(fontFamily = RussoOne, fontSize = 26.sp, color = ZunoColors.textPrimary))
                val next = sh.stars + 1
                val skinIdx = Formulas.SKIN_STARS.indexOf(next)
                val gains = listOf(
                    "Level cap" to "${Formulas.levelCap(sh.stars, b)} → ${Formulas.levelCap(next, b)}",
                    "All stats" to "+${Math.round(b.stats.starBonus * 100)}%",
                    "Skill level cap" to "${Formulas.skillCap(sh.stars, b)} → ${Formulas.skillCap(next, b)}",
                    "Unlocks" to if (skinIdx > 0) "Skin ${SkinNames.name(sh.genome, skinIdx)}" else if (next > 5) "Star aura" else "Stronger skills",
                )
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    gains.forEach { (k, v) ->
                        Row(Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(8.dp)).background(ZunoColors.surfaceSunken).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(k, Modifier.weight(1f), fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSecondary)
                            Text(v, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.feedbackSuccessSoft)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Cost", fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSecondary)
                    CurrencyIcon(Currency.Essence)
                    Text("${Num.full(cost)} Essence", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = if (ok) Color(0xFFF5D0FE) else ZunoColors.feedbackDangerText)
                    Box(Modifier.weight(1f))
                    Text("Recycle spare Shapes for Essence", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                }
                if (ok) ZButton("ASCEND", {
                    scope.launch {
                        if (applyOp(app) { ShapeOps.ascend(it, id, b) } == null) {
                            fx.claim(); app.audio.play(Cue.LevelUp); revealed = true
                            stamp.snapTo(1.6f); stamp.animateTo(1f, tween(350, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)))
                        }
                    }
                }, Modifier.fillMaxWidth(), kind = ButtonKind.Reward, height = 48.dp, fontSize = 18.sp, display = true, glow = false)
                else ZButton("Not enough Essence · Recycle Shapes", onRecycle, Modifier.fillMaxWidth(), kind = ButtonKind.Danger, height = 48.dp, fontSize = 15.sp)
            }
        }
        if (revealed) {
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0x59FFC83D), Color(0xE6050814)))), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${sh.stars}★", Modifier.graphicsLayer { scaleX = stamp.value; scaleY = stamp.value },
                        style = TextStyle(fontFamily = RussoOne, fontSize = 64.sp, lineHeight = 70.sp, color = ZunoColors.feedbackReward, shadow = Shadow(Color(0xFF7A4E00), Offset(0f, 8f), 0f)))
                    Text("Ascended! Level cap is now ${sh.levelCap(b)}.", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = ZunoColors.textPrimary)
                    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ZButton("Ascend again", { revealed = false }, Modifier.width(160.dp), kind = ButtonKind.Secondary, fontSize = 14.sp)
                        ZButton("Done", onBack, Modifier.width(160.dp), fontSize = 14.sp, glow = false)
                    }
                }
            }
        }
    }
}

/** S44 · Skills: four tabs, details, upgrade with Coins + Essence up to the star cap. */
@Composable
fun SkillsScreen(id: Long, initial: Int, onBack: () -> Unit, onAscend: () -> Unit) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val toast = LocalToaster.current
    val fx = LocalFeedback.current
    val scope = rememberCoroutineScope()
    val sh = s.shape(id) ?: return
    var sel by rememberSaveable { mutableIntStateOf(initial.coerceIn(0, 3)) }
    val skills = sh.skills.all
    val cap = sh.skillCap(b)
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(500f, 180f, 380f, 220f, sh.genome.element.color().copy(alpha = 0.18f)))) {
        DesignStage {
            ScreenHeader("Skills", onBack, "Back to Shape", top = 10.dp, subtitle = sh.genome.name) {
                CurrencyPill(Currency.Coins, s.wallet.coins); CurrencyPill(Currency.Essence, s.wallet.essence)
            }
            Column(Modifier.offset(24.dp, 64.dp).width(196.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                skills.forEachIndexed { i, sk ->
                    val on = i == sel
                    val color = skillColor(i, sh)
                    Row(
                        Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(14.dp)).background(if (on) ZunoColors.surfaceRaised2 else ZunoColors.surfaceRaised)
                            .border(2.dp, if (on) color else Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp)).pressable(role = Role.Tab, label = "${sk.slot.label}, ${sk.name}") { sel = i }.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ZIcon(SkillTexts.icon(sk), 24.dp, fill = color)
                        Column(Modifier.weight(1f)) {
                            Text(sk.name, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.textPrimary, maxLines = 1)
                            Text("${sk.slot.label} · Lv ${sh.skillLevels.getOrElse(i) { 1 }}", fontFamily = Rubik, fontSize = 11.sp, color = ZunoColors.textSecondary)
                        }
                    }
                }
            }
            val sk = skills[sel]
            val lv = sh.skillLevels.getOrElse(sel) { 1 }
            val color = skillColor(sel, sh)
            val atMax = lv >= cap
            val (cc, ce) = Formulas.skillCost(lv, b)
            val ok = s.wallet.coins >= cc && s.wallet.essence >= ce
            Column(
                Modifier.align(Alignment.TopEnd).offset((-24).dp, 64.dp).width(540.dp).height(284.dp).clip(PANEL).background(Color(0xEB121933)).border(1.dp, Color.White.copy(alpha = 0.08f), PANEL)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(ZunoColors.surfaceSunken).border(2.dp, color, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { ZIcon(SkillTexts.icon(sk), 28.dp, fill = color) }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(sk.name, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = ZunoColors.textPrimary)
                        Text("${sk.slot.label} · ${SkillTexts.type(sk)}", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                    }
                    Box(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Lv $lv / $cap", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = color)
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { repeat(cap.coerceAtMost(12)) { k -> Box(Modifier.width(14.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(if (k < lv) color else Color.White.copy(alpha = 0.14f))) } }
                    }
                }
                Text(SkillTexts.describe(sk, lv), fontFamily = Rubik, fontSize = 13.sp, lineHeight = 19.sp, color = ZunoColors.textSoft)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SkillTexts.rows(sk, lv).forEach { (k, now, next) ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(ZunoColors.surfaceSunken).padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(k, fontFamily = Rubik, fontSize = 11.sp, color = ZunoColors.textSecondary)
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(now, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ZunoColors.textPrimary)
                                if (!atMax && next.isNotEmpty()) Text(next, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.feedbackSuccessSoft)
                            }
                        }
                    }
                }
                Box(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (atMax) {
                        Text("Max level for ${sh.stars}★. Ascend to raise the cap to ${cap + 1}.", Modifier.weight(1f), fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSoft)
                        ZButton("Go to Ascend", onAscend, Modifier.width(180.dp), kind = ButtonKind.Reward, fontSize = 14.sp, glow = false)
                    } else {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Cost", fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSecondary)
                            CurrencyIcon(Currency.Coins); Text(Num.full(cc), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = if (s.wallet.coins >= cc) ZunoColors.feedbackRewardSoft else ZunoColors.feedbackDangerText)
                            CurrencyIcon(Currency.Essence); Text(Num.full(ce), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = if (s.wallet.essence >= ce) Color(0xFFF5D0FE) else ZunoColors.feedbackDangerText)
                        }
                        ZButton(if (ok) "Upgrade to Lv ${lv + 1}" else "Not enough", {
                            scope.launch {
                                val r = applyOp(app) { ShapeOps.upgradeSkill(it, id, sel, b, app.time.localDay(), app.time.weekKey()) }
                                if (r == null) { fx.claim(); toast.show("${sk.name} is now Lv ${lv + 1}.") }
                            }
                        }, Modifier.width(180.dp), kind = if (ok) ButtonKind.Primary else ButtonKind.Danger, fontSize = 15.sp, glow = false,
                            enabled = ok, onDisabledClick = { toast.show("Earn Coins in battles and Essence by recycling Shapes.") })
                    }
                }
            }
        }
    }
}

private fun skillColor(i: Int, sh: com.zunogen.shapelegends.game.save.OwnedShape): Color = when (i) {
    2 -> ZunoColors.brandEnergy
    3 -> ZunoColors.feedbackReward
    else -> sh.genome.element.color()
}

/** Skin names: one per element palette. */
object SkinNames {
    private val NAMES = mapOf(
        "Fire" to listOf("Ember", "Amber", "Rose", "Solar"), "Water" to listOf("Tide", "Lagoon", "Iris", "Reef"),
        "Earth" to listOf("Clay", "Ochre", "Terra", "Moss"), "Air" to listOf("Mint", "Spring", "Sky", "Meadow"),
        "Light" to listOf("Dawn", "Halo", "Peach", "Pearl"), "Shadow" to listOf("Void", "Violet", "Orchid", "Dusk"),
    )
    fun name(g: com.zunogen.shapelegends.game.procgen.Genome, skin: Int): String =
        NAMES.getValue(g.element.label)[Formulas.skinPalette(g, skin)]
}

/** S45 · Skins: the element's four palettes, unlocked by stars. */
@Composable
fun SkinsScreen(id: Long, onBack: () -> Unit, onAscend: () -> Unit) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val fx = LocalFeedback.current
    val scope = rememberCoroutineScope()
    val sh = s.shape(id) ?: return
    var preview by rememberSaveable { mutableIntStateOf(sh.skin) }
    val g = sh.genome
    val pal = ShapeData.PAL.getValue(g.element.label)
    fun colors(skin: Int) = pal.variants[Formulas.skinPalette(g, skin)].map { Color(it) }
    val cur = colors(preview)
    val locked = sh.stars < Formulas.SKIN_STARS[preview]
    val equipped = preview == sh.skin
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(170f, 200f, 240f, 220f, cur[1].copy(alpha = 0.33f)))) {
        DesignStage {
            ScreenHeader("Skins", onBack, "Back to Shape", top = 10.dp, subtitle = g.name)
            Row(Modifier.offset(24.dp, 66.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(SkinNames.name(g, preview), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ZunoColors.textPrimary)
                com.zunogen.shapelegends.ui.components.Tag(
                    if (equipped) "EQUIPPED" else if (locked) "LOCKED" else "PREVIEW",
                    if (equipped) ZunoColors.feedbackSuccess else if (locked) ZunoColors.disabledFill else ZunoColors.surfaceRaised2,
                    if (equipped) Color(0xFF052E16) else ZunoColors.textSoft,
                )
            }
            ShapeFighter(g, 190.dp, Modifier.offset(70.dp, 104.dp), animate = true, skin = preview)
            Column(Modifier.align(Alignment.TopEnd).offset((-24).dp, 66.dp).width(446.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (row in (0..3).chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { i ->
                        val need = Formulas.SKIN_STARS[i]
                        val lk = sh.stars < need
                        val on = i == preview
                        val c = colors(i)
                        Row(
                            Modifier.weight(1f).height(112.dp).graphicsLayer { alpha = if (lk) 0.55f else 1f }.clip(RoundedCornerShape(16.dp)).background(ZunoColors.surfaceRaised)
                                .border(2.dp, if (on) ZunoColors.brandEnergy else Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                                .pressable(label = "${SkinNames.name(g, i)} skin, " + if (lk) "locked until $need stars" else if (i == sh.skin) "equipped" else "owned") { preview = i }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ShapeFighter(g, 80.dp, skin = i, showShadow = false)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(SkinNames.name(g, i), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ZunoColors.textPrimary)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { c.take(3).forEach { col -> Box(Modifier.size(14.dp).clip(RoundedCornerShape(4.dp)).background(col)) } }
                                Text(if (lk) "Unlocks at $need★" else if (i == sh.skin) "Worn now" else "Owned", fontFamily = Rubik, fontSize = 12.sp, color = if (lk) ZunoColors.feedbackRewardSoft else ZunoColors.textSecondary)
                            }
                        }
                    }
                }
            }
            Row(Modifier.align(Alignment.TopEnd).offset((-24).dp, 304.dp).width(446.dp)) {
                when {
                    equipped -> ZButton("Equipped", {}, Modifier.fillMaxWidth(), enabled = false, onDisabledClick = {})
                    locked -> ZButton("Reach ${Formulas.SKIN_STARS[preview]}★ to unlock · Ascend", onAscend, Modifier.fillMaxWidth(), kind = ButtonKind.Reward, glow = false, fontSize = 15.sp)
                    else -> ZButton("Equip ${SkinNames.name(g, preview)}", {
                        fx.confirm(); scope.launch { applyOp(app) { ShapeOps.equipSkin(it, id, preview) } }
                    }, Modifier.fillMaxWidth(), fontSize = 15.sp, glow = false)
                }
            }
        }
    }
}
