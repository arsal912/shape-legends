package com.zunogen.shapelegends.feature.modes

import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.LocalApp
import com.zunogen.shapelegends.feature.common.DesignStage
import com.zunogen.shapelegends.feature.common.Derived
import com.zunogen.shapelegends.feature.common.items
import com.zunogen.shapelegends.feature.common.saveState
import com.zunogen.shapelegends.game.balance.RewardSpec
import com.zunogen.shapelegends.game.content.ArenaGenerator
import com.zunogen.shapelegends.game.content.ChallengeGenerator
import com.zunogen.shapelegends.game.content.ChallengeKind
import com.zunogen.shapelegends.game.content.ChallengeSpec
import com.zunogen.shapelegends.game.content.TowerGenerator
import com.zunogen.shapelegends.game.model.Element
import com.zunogen.shapelegends.game.save.ArenaLogic
import com.zunogen.shapelegends.game.save.ChallengeLogic
import com.zunogen.shapelegends.game.save.OpResult
import com.zunogen.shapelegends.game.util.Num
import com.zunogen.shapelegends.game.util.localDay
import com.zunogen.shapelegends.game.util.secondsToMidnight
import com.zunogen.shapelegends.game.util.weekKey
import com.zunogen.shapelegends.ui.components.ButtonKind
import com.zunogen.shapelegends.ui.components.Currency
import com.zunogen.shapelegends.ui.components.Glow
import com.zunogen.shapelegends.ui.components.IconPaths
import com.zunogen.shapelegends.ui.components.LocalFeedback
import com.zunogen.shapelegends.ui.components.LocalToaster
import com.zunogen.shapelegends.ui.components.ScreenHeader
import com.zunogen.shapelegends.ui.components.SectionLabel
import com.zunogen.shapelegends.ui.components.ZButton
import com.zunogen.shapelegends.ui.components.ZIcon
import com.zunogen.shapelegends.ui.components.pressable
import com.zunogen.shapelegends.ui.components.screenBackground
import com.zunogen.shapelegends.ui.fighter.ShapeFighter
import com.zunogen.shapelegends.ui.theme.RussoOne
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoColors
import com.zunogen.shapelegends.ui.theme.color
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

interface ModesNav {
    /** [back] pops one screen; [hub] goes to the Battle modes hub (S60), as the design's "Back to modes" does. */
    fun back(); fun hub(); fun home(); fun campaign(); fun tower(); fun arena(); fun arenaRank(); fun challenges()
    fun challenge(id: String); fun training(); fun versus(mode: String, key: String); fun team(mode: String, key: String)
    fun preview(feature: String); fun tickets()
}

/** Features gated by campaign progress, with their S16 look. */
enum class Feature(val key: String, val title: String, val body: String, val accent: Color, val bg: Color, val icon: String) {
    Forge("forge", "FORGE", "Spend Forge Cores to create brand-new Shapes. One forge a day is free.", Color(0xFFA78BFA), Color(0xFF2E1A5A), IconPaths.HEX),
    Tower("tower", "ENDLESS TOWER", "Climb floor after floor against tougher teams. Every 10th floor is a boss with a milestone reward.", Color(0xFF5EEAD4), Color(0xFF0E3A44), IconPaths.TOWER),
    Challenges("challenges", "CHALLENGES", "Three daily challenges with twisted rules, a weekly gauntlet and a rotating 3-day trial.", Color(0xFFFFC83D), Color(0xFF3A2A08), IconPaths.BOLT),
    Fusion("fusion", "FUSION", "Combine two Shapes into a new one that inherits traits from both parents.", Color(0xFFF0ABFC), Color(0xFF3A1240), IconPaths.SPARK),
    Arena("arena", "ARENA", "Battle rival teams and climb from Bronze to Legend. Rivals are simulated on your device, so it works offline.", Color(0xFFEF4444), Color(0xFF2A1216), "M5 19 L19 5 M15 5 H19 V9 M19 19 L5 5 M5 9 V5 H9");

    fun gate(b: com.zunogen.shapelegends.game.balance.Balance): Int = when (this) {
        Forge -> b.features.forge; Tower -> b.features.tower; Challenges -> b.features.challenges
        Fusion -> b.features.fusion; Arena -> b.features.arena
    }

    /** One-time gift when the feature opens. */
    fun gift(b: com.zunogen.shapelegends.game.balance.Balance): RewardSpec = if (this == Arena) RewardSpec(tickets = b.arena.ticketsPerDay.toLong()) else RewardSpec()

    companion object {
        fun of(key: String) = entries.firstOrNull { it.key == key }
    }
}

// ---- S16 · Feature unlocked ------------------------------------------------------------------------

/** Shown once when a feature unlocks (claim "unlock:<key>"), or as a preview while it is still locked. */
@Composable
fun FeatureUnlockScreen(key: String, preview: Boolean, onGo: () -> Unit, onLater: () -> Unit) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val f = Feature.of(key) ?: run { onLater(); return }
    val b = app.balance
    val open = Derived.unlocked(f.gate(b), s)
    val gift = f.gift(b)
    LaunchedEffect(f, open) {
        if (open && !preview) app.store.claim("unlock:${f.key}") { com.zunogen.shapelegends.game.save.GameLogic.grant(it, gift, b) }
    }
    val spin = if (com.zunogen.shapelegends.ui.theme.LocalReduceMotion.current) 0f
    else rememberInfiniteTransition(label = "rays").animateFloat(0f, 360f, infiniteRepeatable(tween(30000, easing = LinearEasing)), label = "r").value
    Box(Modifier.fillMaxSize().background(ZunoColors.surfaceNight)) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2, size.height * 0.42f)
            for (i in 0 until 20) rotate(spin + i * 18f, c) {
                drawArc(f.accent.copy(alpha = 0.08f), -4.5f, 9f, true, topLeft = Offset(c.x - size.width, c.y - size.width), size = androidx.compose.ui.geometry.Size(size.width * 2, size.width * 2))
            }
        }
        DesignStage {
            val shape = RoundedCornerShape(22.dp)
            Column(
                Modifier.align(Alignment.TopCenter).padding(top = 20.dp).width(440.dp).clip(shape)
                    .background(Brush.verticalGradient(listOf(f.bg, ZunoColors.surfaceRaised))).border(2.dp, f.accent, shape).padding(horizontal = 22.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(if (open) "NEW MODE UNLOCKED" else "UNLOCKS AT ${Derived.gateLabel(f.gate(b), b).uppercase()}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 3.sp, color = f.accent)
                ZIcon(f.icon, 64.dp, stroke = ZunoColors.textPrimary, strokeWidth = 1.6f)
                Text(f.title, style = TextStyle(fontFamily = RussoOne, fontSize = 32.sp, lineHeight = 36.sp, color = ZunoColors.textPrimary))
                Text(f.body, Modifier.width(360.dp), fontFamily = Rubik, fontSize = 13.sp, lineHeight = 19.sp, color = ZunoColors.textSoft, textAlign = TextAlign.Center)
                if (gift.tickets > 0) {
                    val pill = RoundedCornerShape(999.dp)
                    Box(Modifier.height(30.dp).clip(pill).background(ZunoColors.surfaceBase).border(1.dp, Color(0x80FFC83D), pill).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Text("Unlock gift: ${gift.tickets} Arena Tickets", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.feedbackRewardSoft)
                    }
                }
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (open) {
                        ZButton("Later", onLater, Modifier.width(130.dp), kind = ButtonKind.Secondary, fontSize = 14.sp)
                        ZButton("Go to ${f.title.lowercase().replaceFirstChar { it.uppercase() }.replace("Endless tower", "Tower")}", onGo, Modifier.width(180.dp), fontSize = 15.sp, glow = false)
                    } else {
                        ZButton("Got it", onLater, Modifier.width(180.dp), kind = ButtonKind.Secondary, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

/** The first feature that opened but has not been announced yet. */
fun pendingUnlock(s: com.zunogen.shapelegends.game.save.SaveState, b: com.zunogen.shapelegends.game.balance.Balance): Feature? =
    Feature.entries.firstOrNull { Derived.unlocked(it.gate(b), s) && "unlock:${it.key}" !in s.claims }

// ---- S60 · Battle modes ----------------------------------------------------------------------------

@Composable
fun ModesScreen(nav: ModesNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val day = app.time.localDay()
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(400f, 200f, 420f, 220f, Color(0xFF1A1F48)))) {
        DesignStage {
            ScreenHeader("Battle modes", nav::home, "Back to Home", top = 10.dp)
            Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 66.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val ch = s.campaign.next / b.campaign.stagesPerChapter
                ModeCard("Campaign", "Endless chapters, each with a boss.", "Chapter ${ch + 1} · ${s.campaign.next % b.campaign.stagesPerChapter}/${b.campaign.stagesPerChapter}",
                    IconPaths.FLAG, Color(0xFFC4B5FD), Color(0xFF2E2A7A), null, 0, nav::campaign)
                ModeCard("Endless Tower", "Climb as high as you can. Harder every floor.", if (s.tower.best > 0) "Best floor ${Num.full(s.tower.best)}" else "Not climbed yet",
                    IconPaths.TOWER, Color(0xFF5EEAD4), Color(0xFF0E3A44), Feature.Tower.takeUnless { Derived.unlocked(it.gate(b), s) }?.let { Derived.gateLabel(it.gate(b), b) }, 0) {
                    if (Derived.unlocked(b.features.tower, s)) nav.tower() else nav.preview("tower")
                }
                ModeCard("Arena", "Ranked fights against rival teams.", "${ArenaGenerator.rank(s.arena.rating, b).name} · ${s.arena.rating}",
                    Feature.Arena.icon, Color(0xFFFCA5A5), Color(0xFF3A1216), Feature.Arena.takeUnless { Derived.unlocked(it.gate(b), s) }?.let { Derived.gateLabel(it.gate(b), b) }, 0) {
                    if (Derived.unlocked(b.features.arena, s)) nav.arena() else nav.preview("arena")
                }
                val open = if (Derived.unlocked(b.features.challenges, s)) ChallengeLogic.openDailies(s, day, b) else 0
                ModeCard("Challenges", "New twisted rules every day and week.", "$open new · ${Num.timer(app.time.secondsToMidnight())}",
                    IconPaths.BOLT, Color(0xFFFFE7A3), Color(0xFF3A2A08), Feature.Challenges.takeUnless { Derived.unlocked(it.gate(b), s) }?.let { Derived.gateLabel(it.gate(b), b) }, open) {
                    if (Derived.unlocked(b.features.challenges, s)) nav.challenges() else nav.preview("challenges")
                }
                ModeCard("Training", "Practise combos on a dummy. No rewards, no risk.", "Always open", IconPaths.GAMEPAD, ZunoColors.textSoft, ZunoColors.surfaceRaised2, null, 0, nav::training)
            }
        }
    }
}

@Composable
private fun RowScope.ModeCard(title: String, body: String, foot: String, icon: String, accent: Color, top: Color, lockedAt: String?, badge: Int, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(Modifier.weight(1f).height(270.dp)) {
        Column(
            Modifier.fillMaxSize().clip(shape)
                .background(if (lockedAt != null) Brush.verticalGradient(listOf(ZunoColors.surfaceSunken, ZunoColors.surfaceSunken)) else Brush.verticalGradient(0f to top, 0.7f to ZunoColors.surfaceRaised))
                .border(1.dp, if (lockedAt != null) Color.White.copy(alpha = 0.24f) else accent.copy(alpha = 0.4f), shape)
                .pressable(label = if (lockedAt != null) "$title, locked until $lockedAt" else title, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ZIcon(icon, 56.dp, stroke = if (lockedAt != null) ZunoColors.textSecondary else accent, strokeWidth = 1.6f)
            Text(title, style = TextStyle(fontFamily = RussoOne, fontSize = 18.sp, lineHeight = 22.sp, color = if (lockedAt != null) ZunoColors.textSoft else ZunoColors.textPrimary))
            Text(body, fontFamily = Rubik, fontSize = 12.sp, lineHeight = 17.sp, color = if (lockedAt != null) ZunoColors.textSecondary else ZunoColors.textSoft)
            Box(Modifier.weight(1f))
            if (lockedAt != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ZIcon(IconPaths.LOCK, 12.dp, stroke = ZunoColors.feedbackRewardSoft, strokeWidth = 2.6f)
                    Text(lockedAt, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.feedbackRewardSoft)
                }
                Text("Tap to preview unlock", fontFamily = Rubik, fontSize = 11.sp, color = ZunoColors.textLink)
            } else Text(foot, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = accent, maxLines = 1)
        }
        if (badge > 0) com.zunogen.shapelegends.ui.components.Badge(badge, Modifier.align(Alignment.TopEnd).offset(4.dp, (-6).dp))
    }
}

// ---- S61 · Endless Tower ---------------------------------------------------------------------------

@Composable
fun TowerScreen(nav: ModesNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val next = s.tower.next
    var sel by rememberSaveable { mutableLongStateOf(next) }
    val top = next + 10
    val floors = remember(next) { (top downTo 1L).toList() }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (top - next - 3).toInt().coerceAtLeast(0))
    val spec = remember(sel, s.installSalt) { TowerGenerator.generate(sel, s.installSalt, b) }
    val mine = s.teamPower(b)
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0xFF0A2A33), 0.6f to ZunoColors.surfaceBase))) {
        DesignStage {
            ScreenHeader("Endless Tower", nav::hub, "Back to modes", top = 10.dp) {
                TagPill(if (s.tower.best > 0) "Best floor ${Num.full(s.tower.best)}" else "No floors yet", Color(0xFF0E3A44), Color(0x805EEAD4), ZunoColors.brandMint)
                Text("Every 5th floor is elite, every 10th a boss. It never ends.", Modifier.weight(1f), fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary, textAlign = TextAlign.End, maxLines = 2)
            }
            LazyColumn(Modifier.offset(24.dp, 64.dp).width(330.dp).height(284.dp), state = list, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(floors, key = { it }) { n ->
                    val on = n == sel
                    val tag = if (TowerGenerator.isBoss(n, b)) "BOSS" else if (TowerGenerator.isElite(n, b)) "ELITE" else null
                    val shape = RoundedCornerShape(12.dp)
                    Row(
                        Modifier.padding(end = 6.dp).fillMaxWidth().height(40.dp).graphicsLayer { alpha = if (n > next) 0.7f else 1f }.clip(shape)
                            .background(if (n == next) Color(0xFF0E3A44) else ZunoColors.surfaceRaised)
                            .border(2.dp, if (on) ZunoColors.brandEnergy else if (n == next) Color(0x805EEAD4) else Color.White.copy(alpha = 0.08f), shape)
                            .pressable(role = Role.RadioButton, label = "Floor $n${tag?.let { ", ${it.lowercase()}" } ?: ""}, ${if (n < next) "cleared" else if (n == next) "next" else "locked"}") { sel = n }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("F ${Num.full(n)}", Modifier.width(64.dp), style = TextStyle(fontFamily = RussoOne, fontSize = 15.sp, color = ZunoColors.textPrimary), maxLines = 1)
                        if (tag != null) FloorTag(tag)
                        Box(Modifier.weight(1f))
                        Text(if (n < next) "Cleared" else if (n == next) "Next" else "Locked", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                            color = if (n < next) ZunoColors.feedbackSuccessSoft else if (n == next) ZunoColors.brandMint else ZunoColors.textLabel)
                    }
                }
            }
            val panel = RoundedCornerShape(18.dp)
            Column(
                Modifier.align(Alignment.TopEnd).offset((-24).dp, 64.dp).width(406.dp).height(284.dp).clip(panel).background(Color(0xEB121933))
                    .border(1.dp, Color(0x4D5EEAD4), panel).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Floor ${Num.full(sel)}", style = TextStyle(fontFamily = RussoOne, fontSize = 22.sp, color = ZunoColors.textPrimary), maxLines = 1)
                    spec.tag?.let { FloorTag(it) }
                    Box(Modifier.weight(1f))
                    val pc = if (spec.targetPower > mine * 1.1) ZunoColors.feedbackDangerSoft else if (spec.targetPower > mine) ZunoColors.feedbackRewardSoft else ZunoColors.feedbackSuccessSoft
                    Text("Enemy power ", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                    Text(Num.compact(spec.targetPower), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = pc)
                    Text(" · yours ${Num.compact(mine)}", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                }
                Row(Modifier.height(76.dp).fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    spec.enemies.forEach { ShapeFighter(it.genome, 64.dp, flip = true) }
                    Box(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        (spec.modifiers.map { it.label }.ifEmpty { listOf("No modifiers") }).forEach { ModChip(it) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Rewards", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSoft)
                    RewardInline(spec.reward.copy(playerXp = 0, seasonXp = 0))
                    spec.milestone?.let { m -> Text("+ milestone", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary); RewardInline(m) }
                }
                // The next boss floor above your best is the next milestone.
                val every = b.tower.bossEvery.toLong()
                val target = (s.tower.best / every + 1) * every
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        Text("Floor ${Num.full(target)} milestone chest", Modifier.weight(1f), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.textPrimary)
                        Text("${Num.full(s.tower.best)} / ${Num.full(target)}", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                    }
                    com.zunogen.shapelegends.ui.components.Bar((s.tower.best - (target - every)).toFloat() / every, ZunoColors.brandMint, height = 8.dp)
                }
                Box(Modifier.weight(1f))
                val cta = RoundedCornerShape(14.dp)
                when {
                    sel == next -> Box(
                        Modifier.fillMaxWidth().height(46.dp).clip(cta).background(Brush.verticalGradient(listOf(Color(0xFF14B8A6), Color(0xFF0F766E))))
                            .pressable(label = "Climb to floor $sel") { nav.versus(com.zunogen.shapelegends.battle.Modes.TOWER, sel.toString()) },
                        contentAlignment = Alignment.Center,
                    ) { Text("CLIMB TO FLOOR ${Num.full(sel)}", style = TextStyle(fontFamily = RussoOne, fontSize = 18.sp, letterSpacing = 2.sp, color = Color.White)) }
                    sel < next -> StatusBar("Cleared. Tower floors can't be replayed.", ZunoColors.feedbackSuccessSoft, Color(0x664ADE80), dashed = false)
                    else -> StatusBar("Clear floor ${Num.full(next)} first", ZunoColors.textSecondary, Color.White.copy(alpha = 0.24f), dashed = true)
                }
            }
        }
    }
}

@Composable
private fun FloorTag(tag: String) {
    Box(Modifier.height(20.dp).clip(RoundedCornerShape(6.dp)).background(if (tag == "BOSS") ZunoColors.feedbackDanger else Color(0xFFA855F7)).padding(horizontal = 7.dp), contentAlignment = Alignment.Center) {
        Text(tag, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.White)
    }
}

@Composable
private fun ModChip(text: String, bg: Color = Color(0xFF2A1F05), fg: Color = ZunoColors.feedbackRewardSoft, border: Color? = Color(0x80FFC83D), small: Boolean = false) {
    val pill = RoundedCornerShape(999.dp)
    Box(Modifier.height(if (small) 22.dp else 24.dp).clip(pill).background(bg).let { m -> border?.let { m.border(1.dp, it, pill) } ?: m }.padding(horizontal = if (small) 7.dp else 8.dp), contentAlignment = Alignment.Center) {
        Text(text, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = if (small) 11.sp else 12.sp, color = fg, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun TagPill(text: String, bg: Color, border: Color, fg: Color) {
    val pill = RoundedCornerShape(999.dp)
    Box(Modifier.height(26.dp).clip(pill).background(bg).border(1.dp, border, pill).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
        Text(text, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = fg, maxLines = 1)
    }
}

@Composable
private fun RewardInline(r: RewardSpec) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        r.items().forEach { (c, n) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                ZIcon(c.icon, 14.dp)
                Text(Num.compact(n), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = when (c) {
                    Currency.Coins -> ZunoColors.feedbackRewardSoft; Currency.Essence -> Color(0xFFF5D0FE); Currency.Gems -> ZunoColors.brandMint; else -> ZunoColors.textPrimary
                })
            }
        }
    }
}

@Composable
private fun StatusBar(text: String, fg: Color, border: Color, dashed: Boolean) {
    val shape = RoundedCornerShape(14.dp)
    Box(Modifier.fillMaxWidth().height(46.dp).clip(shape).background(ZunoColors.surfaceSunken).border(1.dp, border, shape), contentAlignment = Alignment.Center) {
        Text(text, fontFamily = Rubik, fontWeight = if (dashed) FontWeight.SemiBold else FontWeight.Bold, fontSize = 14.sp, color = fg)
    }
}

// ---- S62 · Arena -----------------------------------------------------------------------------------

private val SILVER = Color(0xFFCBD5E1)

fun rankColor(tier: String): Color = when (tier) {
    "Bronze" -> Color(0xFFD6A36B); "Silver" -> SILVER; "Gold" -> Color(0xFFFFC83D); "Platinum" -> Color(0xFF7DD3FC)
    "Diamond" -> Color(0xFFA5B4FC); "Master" -> Color(0xFFF0ABFC); else -> Color(0xFFFF9BE0)
}

@Composable
fun RankShield(tier: String, size: Dp) {
    val c = rankColor(tier)
    ZIcon(
        com.zunogen.shapelegends.ui.components.IconSpec(listOf(
            com.zunogen.shapelegends.ui.components.IconPart("M48 4 L88 18 V52 C88 76 70 92 48 100 C26 92 8 76 8 52 V18 Z", fill = c.copy(alpha = 0.35f), stroke = c, strokeWidth = 3f),
            com.zunogen.shapelegends.ui.components.IconPart("M48 30 L54 44 L69 45 L57 55 L61 70 L48 62 L35 70 L39 55 L27 45 L42 44 Z", fill = c),
        ), viewBox = 96f),
        size,
    )
}

@Composable
fun ArenaScreen(nav: ModesNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val toast = LocalToaster.current
    val fx = LocalFeedback.current
    val scope = rememberCoroutineScope()
    val day = app.time.localDay()
    var tab by rememberSaveable { mutableStateOf("opp") }
    var now by remember { mutableLongStateOf(app.time.now()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = app.time.now() } }
    val opps = remember(s.arena.rating, s.arena.refreshIndex, day) { ArenaLogic.opponents(s, day, b) }
    val free = ArenaLogic.freeTickets(s, day, b)
    val rank = ArenaGenerator.rank(s.arena.rating, b)
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(520f, 200f, 380f, 220f, Color(0xFF3A1216)))) {
        DesignStage {
            ScreenHeader("Arena", nav::hub, "Back to modes", top = 10.dp) {
                Row(Modifier.clip(RoundedCornerShape(12.dp)).background(ZunoColors.surfaceBase).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("opp" to "Opponents", "log" to "Battle log").forEach { (k, label) ->
                        val on = tab == k
                        Box(Modifier.height(34.dp).clip(RoundedCornerShape(10.dp)).background(if (on) Color(0xFFB91C1C) else Color.Transparent)
                            .pressable(role = Role.Tab, label = label) { tab = k }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                            Text(label, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (on) Color.White else ZunoColors.textSoft)
                        }
                    }
                }
                Box(Modifier.weight(1f))
                val pill = RoundedCornerShape(999.dp)
                Row(Modifier.height(32.dp).clip(pill).background(Color(0xD9121933)).border(1.dp, Color(0x80EF4444), pill).padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ZIcon(Currency.Tickets.icon, 18.dp)
                    Text("$free / ${b.arena.ticketsPerDay}" + if (s.wallet.tickets > 0) " +${Num.compact(s.wallet.tickets)}" else "", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ZunoColors.textPrimary)
                    Box(Modifier.size(26.dp).clip(RoundedCornerShape(999.dp)).background(ZunoColors.feedbackSuccess).pressable(label = "Get more Arena Tickets", onClick = nav::tickets), contentAlignment = Alignment.Center) {
                        ZIcon(IconPaths.PLUS, 14.dp, stroke = Color(0xFF052E16), strokeWidth = 3f)
                    }
                }
            }
            // Your rank.
            val card = RoundedCornerShape(18.dp)
            Column(
                Modifier.offset(24.dp, 64.dp).width(214.dp).height(284.dp).clip(card).background(Color(0xEB121933)).border(1.dp, rankColor(rank.tier).copy(alpha = 0.35f), card).padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                RankShield(rank.tier, 96.dp)
                Text(rank.name, style = TextStyle(fontFamily = RussoOne, fontSize = 22.sp, color = ZunoColors.textPrimary), maxLines = 1)
                Text("${Num.full(s.arena.rating.toLong())} rating", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ZunoColors.textPrimary)
                val start = ArenaGenerator.rankStartAt(s.arena.rating, b)
                val end = ArenaGenerator.nextRankAt(s.arena.rating, b)
                com.zunogen.shapelegends.ui.components.Bar((s.arena.rating - start).toFloat() / (end - start).coerceAtLeast(1), rankColor(rank.tier), height = 8.dp)
                Text("${end - s.arena.rating} to ${ArenaGenerator.rank(end, b).name}", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                Box(Modifier.weight(1f))
                Text("Peak ${Num.full(s.arena.peak.toLong())} · ${s.arena.wins}W ${s.arena.losses}L", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSoft)
            }
            if (tab == "opp") {
                Row(Modifier.offset(254.dp, 64.dp).width(522.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    opps.forEach { o ->
                        val c = when (o.slot) { 0 -> ZunoColors.feedbackSuccessSoft; 1 -> ZunoColors.feedbackRewardSoft; else -> ZunoColors.feedbackDangerSoft }
                        Column(
                            Modifier.weight(1f).height(236.dp).clip(card).background(ZunoColors.surfaceRaised)
                                .border(1.dp, if (o.slot == 2) Color(0x80EF4444) else Color.White.copy(alpha = 0.08f), card).padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(o.label, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp, color = c)
                            ShapeFighter(o.leader, 84.dp, flip = true)
                            Text(o.name, style = TextStyle(fontFamily = RussoOne, fontSize = 13.sp, color = ZunoColors.textPrimary), maxLines = 1)
                            Text("Power ${Num.compact(o.power)} · ${Num.full(o.rating.toLong())}", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary, maxLines = 1)
                            Row {
                                Text("+${o.winDelta}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.feedbackSuccessSoft)
                                Text(" / ", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.textSecondary)
                                Text("−${o.lossDelta}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.feedbackDangerSoft)
                            }
                            Box(Modifier.weight(1f))
                            val btn = RoundedCornerShape(12.dp)
                            Box(Modifier.fillMaxWidth().height(40.dp).clip(btn).background(Brush.verticalGradient(listOf(Color(0xFFEF4444), Color(0xFFB91C1C))))
                                .pressable(label = "Fight ${o.name}") {
                                    if (ArenaLogic.canFight(s, day, b)) nav.versus(com.zunogen.shapelegends.battle.Modes.ARENA, o.slot.toString())
                                    else { fx.error(); toast.show("No tickets left. They refill to ${b.arena.ticketsPerDay} tomorrow, or get more with Gems.") }
                                }, contentAlignment = Alignment.Center) {
                                Text("Fight", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                            }
                        }
                    }
                }
                Row(Modifier.offset(254.dp, 310.dp).width(522.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val ready = ArenaLogic.freeRefreshReady(s, now)
                    val btn = RoundedCornerShape(12.dp)
                    Row(Modifier.height(38.dp).clip(btn).background(ZunoColors.surfaceRaised2).border(1.dp, Color.White.copy(alpha = 0.16f), btn)
                        .pressable(label = "New opponents") {
                            scope.launch {
                                var res: OpResult? = null
                                app.store.update { st -> ArenaLogic.refresh(st, app.time.now(), b).also { res = it }.let { r -> (r as? OpResult.Ok)?.state ?: st } }
                                if (res is OpResult.Ok) { fx.tap(); if (!ready) toast.show("Used ${b.arena.refreshGems} Gems for new opponents. A free refresh comes back every ${b.arena.freeRefreshMinutes} minutes.") }
                                else { fx.error(); toast.show("Not enough Gems. A free refresh comes back in ${Num.timer((s.arena.freeRefreshAt - now) / 1000)}.") }
                            }
                        }.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ZIcon("M20 12 A8 8 0 1 1 17 5.5 M20 4 V9 H15", 14.dp, stroke = ZunoColors.textPrimary, strokeWidth = 2.4f)
                        Text(if (ready) "New opponents · free" else "New opponents · ${b.arena.refreshGems} Gems", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ZunoColors.textPrimary)
                    }
                    Text("Each fight uses 1 ticket. Tickets refill to ${b.arena.ticketsPerDay} every day.", Modifier.weight(1f), fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary, maxLines = 2)
                }
            } else {
                LazyColumn(Modifier.offset(254.dp, 64.dp).width(522.dp).height(284.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (s.arena.log.isEmpty()) item {
                        Text("No fights yet. Your last ${b.arena.logSize} fights show here.", Modifier.padding(12.dp), fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSecondary)
                    }
                    items(s.arena.log) { e ->
                        Row(Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(12.dp)).background(ZunoColors.surfaceRaised).padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).background(if (e.won) Color(0xFF14532D) else Color(0xFF4C1D1D)), contentAlignment = Alignment.Center) {
                                Text(if (e.won) "W" else "L", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (e.won) ZunoColors.feedbackSuccessSoft else ZunoColors.feedbackDangerSoft)
                            }
                            Text(e.opponent, style = TextStyle(fontFamily = RussoOne, fontSize = 13.sp, color = ZunoColors.textPrimary))
                            Text(ago(now - e.at), fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSecondary)
                            Box(Modifier.weight(1f))
                            Text(if (e.delta >= 0) "+${e.delta}" else "−${-e.delta}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                                color = if (e.delta >= 0) ZunoColors.feedbackSuccessSoft else ZunoColors.feedbackDangerSoft)
                            Text(Num.full(e.rating.toLong()), fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                        }
                    }
                }
            }
        }
    }
}

private fun ago(ms: Long): String {
    val m = ms / 60_000
    return when {
        m < 1 -> "just now"
        m < 60 -> "${m}m ago"
        m < 24 * 60 -> "${m / 60}h ago"
        m < 48 * 60 -> "Yesterday"
        else -> "${m / (24 * 60)} days ago"
    }
}

// ---- S63 · Rank change -----------------------------------------------------------------------------

@Composable
fun ArenaRankScreen(onContinue: () -> Unit) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val ch = s.arena.lastChange
    val scope = rememberCoroutineScope()
    fun done() { scope.launch { app.store.update { it.copy(arena = it.arena.copy(lastChange = null)) }; onContinue() } }
    if (ch == null) { LaunchedEffect(Unit) { onContinue() }; return }
    val from = ArenaGenerator.rank(ch.fromRating, b)
    val to = ArenaGenerator.rank(ch.toRating, b)
    val up = to.order > from.order
    val title = when { to.isLegend && up -> to.name.uppercase(); up -> "PROMOTED!"; else -> "RANK DOWN" }
    val color = when { to.isLegend && up -> Color(0xFFFF9BE0); up -> ZunoColors.feedbackReward; else -> ZunoColors.feedbackDangerSoft }
    val glow = when { to.isLegend -> Color(0xFF2E1A5A); up -> Color(0xFF3A2A08); else -> Color(0xFF2A1216) }
    LaunchedEffect(ch) { app.audio.play(if (up) com.zunogen.shapelegends.audio.Cue.LevelUp else com.zunogen.shapelegends.audio.Cue.UiError) }
    androidx.activity.compose.BackHandler { done() }
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceNight, Glow(400f, 160f, 300f, 240f, glow))) {
        DesignStage {
            Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(title, style = TextStyle(fontFamily = RussoOne, fontSize = 36.sp, lineHeight = 40.sp, color = color))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column(Modifier.graphicsLayer { alpha = 0.6f }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        RankShield(from.tier, 70.dp)
                        Text(from.name, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ZunoColors.textPrimary)
                    }
                    ZIcon("M0 10 H32 M24 3 L33 10 L24 17", 40.dp, stroke = ZunoColors.textSoft, strokeWidth = 2.5f)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        RankShield(to.tier, 92.dp)
                        Text(to.name, style = TextStyle(fontFamily = RussoOne, fontSize = 20.sp, color = ZunoColors.textPrimary))
                    }
                }
                Text(
                    when {
                        up && ch.reward > 0 -> "Reward: ${ch.reward} Gems, sent to your Inbox."
                        up && to.isLegend -> "Legend ranks never end. Every ${b.arena.legendStep} rating adds one."
                        up -> "Back up to ${to.name}."
                        else -> "Win a couple of fights to climb back. Rating ${Num.full(ch.toRating.toLong())}."
                    },
                    fontFamily = Rubik, fontSize = 14.sp, color = ZunoColors.textSoft,
                )
                ZButton("Continue", { done() }, Modifier.width(220.dp), fontSize = 15.sp, glow = false)
            }
            Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (b.arena.tiers.map { it.name } + "Legend 1, 2, 3 …").forEach { t ->
                    val on = t.startsWith(to.tier)
                    val pill = RoundedCornerShape(999.dp)
                    Box(Modifier.height(24.dp).clip(pill).background(if (on) ZunoColors.surfaceRaised2 else ZunoColors.surfaceSunken).border(1.dp, if (on) color else Color.White.copy(alpha = 0.14f), pill).padding(horizontal = 9.dp), contentAlignment = Alignment.Center) {
                        Text(t, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = if (on) Color.White else ZunoColors.textSecondary)
                    }
                }
            }
        }
    }
}

// ---- S64 · Challenges ------------------------------------------------------------------------------

private fun span(seconds: Long): String {
    val d = seconds / 86_400; val h = (seconds % 86_400) / 3600
    return if (d > 0) "${d}d ${h}h" else Num.timer(seconds)
}

fun rewardLabel(r: RewardSpec): String = when {
    r.chests > 0 -> "Epic chest"
    r.cores > 0 -> "${r.cores} Forge Core${if (r.cores == 1L) "" else "s"}"
    r.gems > 0 -> "${Num.compact(r.gems)} Gems"
    r.coins > 0 -> "${Num.compact(r.coins)} Coins"
    else -> "No reward"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChallengesScreen(nav: ModesNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val day = app.time.localDay(); val week = app.time.weekKey()
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) { delay(1000); tick++ } }
    val daily = remember(day, s.campaign.next) { ChallengeGenerator.daily(day, s.installSalt, b, s.campaign.next) }
    val weekly = remember(week) { ChallengeGenerator.weekly(week, s.installSalt, b) }
    val trial = remember(day) { ChallengeGenerator.trial(day, s.installSalt, b) }
    val toMidnight = app.time.secondsToMidnight().also { tick }
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(400f, 120f, 420f, 200f, Color(0xFF2A2008)))) {
        DesignStage {
            ScreenHeader("Challenges", nav::hub, "Back to modes", top = 10.dp) {
                TagPill("Daily resets in ${Num.timer(toMidnight)}", ZunoColors.surfaceRaised, Color.White.copy(alpha = 0.14f), ZunoColors.textPrimary)
                TagPill("Weekly in ${span(toMidnight + (weekly.endsDay - day) * 86_400)}", ZunoColors.surfaceRaised, Color.White.copy(alpha = 0.14f), ZunoColors.textPrimary)
            }
            Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 64.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                daily.forEach { c ->
                    val done = ChallengeLogic.done(s, c.id)
                    val shape = RoundedCornerShape(16.dp)
                    Column(
                        Modifier.weight(1f).height(136.dp).graphicsLayer { alpha = if (done) 0.75f else 1f }.clip(shape)
                            .background(if (done) ZunoColors.surfaceSunken else ZunoColors.surfaceRaised)
                            .border(1.dp, if (done) Color(0x594ADE80) else Color(0x59FFC83D), shape)
                            .let { if (done) it else it.pressable(label = "Daily challenge ${c.name}, reward ${rewardLabel(c.reward)}") { nav.challenge(c.id) } }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(if (done) "DAILY · DONE" else "DAILY", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 2.sp, color = if (done) ZunoColors.feedbackSuccessSoft else ZunoColors.feedbackRewardSoft)
                        Text(c.name, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ZunoColors.textPrimary, maxLines = 1)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            c.modifiers.forEach { ModChip(it.label, if (done) ZunoColors.surfaceRaised2 else Color(0xFF2A1F05), if (done) ZunoColors.textSoft else ZunoColors.feedbackRewardSoft, null, small = true) }
                        }
                        Box(Modifier.weight(1f))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (done) {
                                ZIcon(IconPaths.CHECK, 14.dp, stroke = ZunoColors.feedbackSuccessSoft, strokeWidth = 3f)
                                Text("Reward claimed · ${rewardLabel(c.reward)}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.feedbackSuccessSoft)
                            } else {
                                Flames(c.tier)
                                Box(Modifier.weight(1f))
                                Text(rewardLabel(c.reward), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.feedbackRewardSoft)
                            }
                        }
                    }
                }
            }
            Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 212.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val wStep = ChallengeLogic.weeklyStep(s, weekly.id)
                val wDone = ChallengeLogic.done(s, weekly.id)
                BigChallenge(
                    weekly, "WEEKLY", Color(0xFFA78BFA), Color(0xFF2E1A5A), Color(0x73A78BFA), "Ends in ${span(toMidnight + (weekly.endsDay - day) * 86_400)}",
                    wStep.toFloat() / weekly.steps, if (wDone) "All ${weekly.steps} bosses beaten" else "$wStep / ${weekly.steps} bosses", if (wDone) "Claimed" else rewardLabel(weekly.reward),
                ) { nav.challenge(weekly.id) }
                val best = ChallengeLogic.trialBest(s, trial.id)
                BigChallenge(
                    trial, "TRIAL · ${b.challenges.trialDays} DAYS", ZunoColors.brandMint, Color(0xFF0E3A44), Color(0x735EEAD4), "Ends in ${span(toMidnight + (trial.endsDay - day) * 86_400)}",
                    if (best != null) 1f else 0f, best?.let { "Best: ${Num.timer(it)}" } ?: "Best: none yet", if (ChallengeLogic.done(s, trial.id)) "Claimed" else rewardLabel(trial.reward),
                ) { nav.challenge(trial.id) }
            }
        }
    }
}

@Composable
private fun Flames(n: Int) {
    Row(Modifier.semantics(mergeDescendants = true) { contentDescription = "Difficulty $n of 3" }, horizontalArrangement = Arrangement.spacedBy(1.dp)) {
        for (i in 1..3) ZIcon(IconPaths.FLAME, 12.dp, fill = if (i <= n) Color(0xFFFF8A4C) else Color.White.copy(alpha = 0.18f))
    }
}

@Composable
private fun RowScope.BigChallenge(c: ChallengeSpec, tag: String, tagColor: Color, bg: Color, bd: Color, ends: String, pct: Float, progress: String, reward: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier.weight(1f).height(128.dp).clip(shape).background(Brush.linearGradient(0f to bg, 0.7f to ZunoColors.surfaceRaised)).border(1.dp, bd, shape)
            .pressable(label = "$tag challenge ${c.name}, $progress", onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(tag, Modifier.weight(1f), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 2.sp, color = tagColor)
            Text(ends, fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
        }
        Text(c.name, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = ZunoColors.textPrimary, maxLines = 1)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { c.modifiers.forEach { ModChip(it.label, ZunoColors.surfaceBase, ZunoColors.textPrimary, null) } }
        Box(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.zunogen.shapelegends.ui.components.Bar(pct, tagColor, Modifier.weight(1f))
            Text(progress, fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSoft)
            Text(reward, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.feedbackRewardSoft)
        }
    }
}

// ---- S65 · Challenge detail ------------------------------------------------------------------------

@Composable
fun ChallengeDetailScreen(id: String, nav: ModesNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val day = app.time.localDay(); val week = app.time.weekKey()
    val c = remember(id, day, week) { ChallengeGenerator.byId(id, day, week, s.installSalt, b, s.campaign.next) }
    if (c == null) {
        LaunchedEffect(Unit) { nav.back() }
        return
    }
    val step = if (c.kind == ChallengeKind.Weekly) ChallengeLogic.weeklyStep(s, c.id).coerceAtMost(c.steps - 1) else 0
    val enemies = remember(c.id, step, s.campaign.next) { ChallengeGenerator.enemies(c, step, s.installSalt, b, s.campaign.next) }
    val done = ChallengeLogic.done(s, c.id)
    val toMidnight = app.time.secondsToMidnight()
    // Tip from the actual enemy team; falls back to the challenge element.
    val pair = com.zunogen.shapelegends.feature.campaign.bestCounter(enemies.map { it.genome.element })
    val counter = pair?.first ?: Element.entries.first { it.beats(c.element) }
    val target = pair?.second ?: c.element
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(620f, 200f, 360f, 220f, Color(0xFF3A1A0C)))) {
        DesignStage {
            val over = when (c.kind) {
                ChallengeKind.Daily -> "DAILY CHALLENGE · RESETS ${Num.timer(toMidnight)}"
                ChallengeKind.Weekly -> "WEEKLY GAUNTLET · ENDS IN ${span(toMidnight + (c.endsDay - day) * 86_400).uppercase()}"
                ChallengeKind.Trial -> "TRIAL · ENDS IN ${span(toMidnight + (c.endsDay - day) * 86_400).uppercase()}"
            }
            ScreenHeader(c.name, nav::back, "Back to challenges", top = 10.dp, overline = over, overlineColor = ZunoColors.feedbackRewardSoft)
            Column(Modifier.offset(24.dp, 64.dp).width(420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("RULES FOR THIS BATTLE")
                c.modifiers.forEach { m ->
                    val shape = RoundedCornerShape(14.dp)
                    Row(Modifier.fillMaxWidth().clip(shape).background(ZunoColors.surfaceRaised).border(1.dp, Color(0x59FF8A4C), shape).padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF2A0D1C)), contentAlignment = Alignment.Center) {
                            ZIcon(modIcon(m.kind), 22.dp, fill = Color(0xFFFF8A4C))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(m.label, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ZunoColors.textPrimary)
                            Text(m.text, fontFamily = Rubik, fontSize = 12.sp, lineHeight = 17.sp, color = ZunoColors.textSoft)
                        }
                    }
                }
                val tip = RoundedCornerShape(14.dp)
                Row(Modifier.fillMaxWidth().clip(tip).background(ZunoColors.surfaceSunken).border(1.dp, counter.color().copy(alpha = 0.45f), tip).padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tip", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = counter.color())
                    Text("${counter.label} beats ${target.label}. Bring", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSoft)
                    com.zunogen.shapelegends.ui.components.Tag(counter.label, counter.color(), fontSize = 11.sp)
                    Text("Shapes.", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSoft)
                }
            }
            val panel = RoundedCornerShape(18.dp)
            Column(
                Modifier.align(Alignment.TopEnd).offset((-24).dp, 64.dp).width(316.dp).height(284.dp).clip(panel).background(Color(0xEB121933))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), panel).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SectionLabel("ENEMY TEAM · POWER ${Num.compact(enemies.sumOf { it.power(b) })}")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { enemies.forEach { ShapeFighter(it.genome, 84.dp, flip = true) } }
                InfoRow("Reward") {
                    val r = ChallengeLogic.rewardFor(s, c)
                    Text(if (r.coins + r.gems + r.cores + r.chests == 0L) "Already claimed" else rewardLabel(r), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.textPrimary)
                }
                InfoRow(if (c.kind == ChallengeKind.Weekly) "Progress" else "Your best") {
                    val text = when (c.kind) {
                        ChallengeKind.Weekly -> if (done) "All ${c.steps} bosses beaten" else "Boss ${step + 1} of ${c.steps}"
                        ChallengeKind.Trial -> ChallengeLogic.trialBest(s, c.id)?.let { "Won in ${Num.timer(it)}" } ?: "Not tried yet"
                        ChallengeKind.Daily -> if (done) "Done today" else "Not tried yet"
                    }
                    Text(text, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.textSoft)
                }
                InfoRow("Attempts") {
                    Text(when (c.kind) { ChallengeKind.Daily -> "Unlimited · reward once per day"; ChallengeKind.Weekly -> "Unlimited · one boss per win"; ChallengeKind.Trial -> "Unlimited · beat your best time" },
                        fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.textPrimary)
                }
                Box(Modifier.weight(1f))
                val cta = RoundedCornerShape(14.dp)
                val closed = c.kind == ChallengeKind.Weekly && done
                Box(
                    Modifier.fillMaxWidth().height(46.dp).clip(cta).background(if (closed) Brush.verticalGradient(listOf(ZunoColors.disabledFill, ZunoColors.disabledFill)) else Brush.verticalGradient(listOf(Color(0xFFFFD966), Color(0xFFFFB82E))))
                        .pressable(label = "Choose team") { if (!closed) nav.team(com.zunogen.shapelegends.battle.Modes.CHALLENGE, c.id) },
                    contentAlignment = Alignment.Center,
                ) { Text(if (closed) "GAUNTLET COMPLETE" else "CHOOSE TEAM", style = TextStyle(fontFamily = RussoOne, fontSize = 18.sp, letterSpacing = 2.sp, color = if (closed) ZunoColors.textOnDisabled else ZunoColors.feedbackRewardInk)) }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSecondary)
        value()
    }
}

private fun modIcon(k: com.zunogen.shapelegends.game.content.ModifierKind): String = when (k) {
    com.zunogen.shapelegends.game.content.ModifierKind.BurningGround -> IconPaths.FLAME + " M3 20 H21 V22 H3 Z"
    com.zunogen.shapelegends.game.content.ModifierKind.IronSkin -> IconPaths.SHIELD
    com.zunogen.shapelegends.game.content.ModifierKind.Overcharge -> IconPaths.BOLT
    com.zunogen.shapelegends.game.content.ModifierKind.LowGravity -> "M12 3 L18 9 H14 V21 H10 V9 H6 Z"
    com.zunogen.shapelegends.game.content.ModifierKind.GlassCannon -> IconPaths.SPARK
    com.zunogen.shapelegends.game.content.ModifierKind.SpeedRush -> IconPaths.DASH
    com.zunogen.shapelegends.game.content.ModifierKind.ElementalStorm -> IconPaths.FLAME
    com.zunogen.shapelegends.game.content.ModifierKind.Silence -> "M4 9 H8 L13 5 V19 L8 15 H4 Z M16 9 L22 15 M22 9 L16 15"
    com.zunogen.shapelegends.game.content.ModifierKind.BossRush -> IconPaths.CROWN
    com.zunogen.shapelegends.game.content.ModifierKind.TinyTitans -> IconPaths.HEX
}
