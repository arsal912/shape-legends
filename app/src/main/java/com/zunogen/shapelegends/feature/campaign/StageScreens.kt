package com.zunogen.shapelegends.feature.campaign

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.LocalApp
import com.zunogen.shapelegends.feature.common.DesignStage
import com.zunogen.shapelegends.feature.common.Derived
import com.zunogen.shapelegends.feature.common.items
import com.zunogen.shapelegends.feature.common.saveState
import com.zunogen.shapelegends.game.content.StageGenerator
import com.zunogen.shapelegends.game.model.Element
import com.zunogen.shapelegends.game.model.Pose
import com.zunogen.shapelegends.game.procgen.ShapeData
import com.zunogen.shapelegends.game.save.GameLogic
import com.zunogen.shapelegends.game.util.Num
import com.zunogen.shapelegends.game.util.localDay
import com.zunogen.shapelegends.game.util.weekKey
import com.zunogen.shapelegends.ui.components.ButtonKind
import com.zunogen.shapelegends.ui.components.DesignDecor
import com.zunogen.shapelegends.ui.components.Glow
import com.zunogen.shapelegends.ui.components.IconPart
import com.zunogen.shapelegends.ui.components.IconPaths
import com.zunogen.shapelegends.ui.components.LocalFeedback
import com.zunogen.shapelegends.ui.components.LocalToaster
import com.zunogen.shapelegends.ui.components.RewardTile
import com.zunogen.shapelegends.ui.components.ScreenHeader
import com.zunogen.shapelegends.ui.components.SectionLabel
import com.zunogen.shapelegends.ui.components.Tag
import com.zunogen.shapelegends.ui.components.ZButton
import com.zunogen.shapelegends.ui.components.ZIcon
import com.zunogen.shapelegends.ui.components.pressable
import com.zunogen.shapelegends.ui.components.screenBackground
import com.zunogen.shapelegends.ui.fighter.ShapeFighter
import com.zunogen.shapelegends.ui.theme.RussoOne
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoColors
import com.zunogen.shapelegends.ui.theme.color
import kotlinx.coroutines.launch

/** The element that beats the most of [enemies], and how many it beats. */
fun bestCounter(enemies: List<Element>): Pair<Element, Element>? {
    val best = Element.entries.maxByOrNull { e -> enemies.count { e.beats(it) } } ?: return null
    val target = enemies.firstOrNull { best.beats(it) } ?: return null
    return best to target
}

/** S22 · Stage detail: enemies, power check, goals, rewards, boost, sweep. */
@Composable
fun StageDetailScreen(stage: Long, onBack: () -> Unit, onTeam: () -> Unit, onBattle: () -> Unit) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val toast = LocalToaster.current
    val fx = LocalFeedback.current
    val scope = rememberCoroutineScope()
    val spec = remember(stage, s.installSalt) { StageGenerator.generate(stage, s.installSalt, b) }
    val first = stage >= s.campaign.next
    val myPower = s.teamPower(b)
    val rec = spec.targetPower
    val losses = s.campaign.losses[stage] ?: 0
    val boostReady = losses >= b.campaign.boostAfterLosses
    val freeOn = "boost:$stage" in s.flags
    // Without the free boost, a Boost +10% item from the inventory can be armed instead.
    val boostItems = s.item("boost")
    val itemOn = "boostItem:$stage" in s.flags && boostItems > 0
    val boostOn = if (boostReady) freeOn else itemOn
    val canToggle = boostReady || boostItems > 0
    val stars = s.campaign.stars[stage] ?: 0
    val sweepLeft = GameLogic.sweepsLeft(s, app.time.localDay(), b)
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(300f, 200f, 500f, 220f, spec.element.color().copy(alpha = 0.22f)))) {
        DesignStage {
            ScreenHeader("Stage ${spec.label}", onBack, "Back to chapter map", overline = "${spec.chapterName.uppercase()} · STAGE ${spec.inChapter + 1} OF ${b.campaign.stagesPerChapter}",
                overlineColor = spec.element.color().copy(alpha = 0.9f), top = 10.dp) {
                if (stars > 0) com.zunogen.shapelegends.ui.components.StarRow(stars, 3, 18.dp)
            }
            val panel = RoundedCornerShape(18.dp)
            Column(
                Modifier.offset(24.dp, 64.dp).width(386.dp).height(228.dp).clip(panel).background(Color(0xD9121933)).border(1.dp, Color.White.copy(alpha = 0.08f), panel).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SectionLabel("ENEMY TEAM")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(3) { i ->
                        val e = spec.enemies.getOrNull(i)
                        val cell = RoundedCornerShape(14.dp)
                        Column(
                            Modifier.weight(1f).height(100.dp).clip(cell).background(ZunoColors.surfaceSunken).border(1.dp, Color.White.copy(alpha = 0.08f), cell).padding(top = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            if (e != null) {
                                ShapeFighter(e.genome, 64.dp, flip = true, showShadow = false)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Tag(e.genome.element.label, e.genome.element.color(), height = 18.dp, fontSize = 11.sp)
                                    Text("Lv ${Num.compact(e.level.toLong())}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.feedbackDangerSoft)
                                }
                            } else {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("—", fontFamily = Rubik, fontSize = 14.sp, color = ZunoColors.textDisabled) }
                            }
                        }
                    }
                }
                val strong = myPower >= rec
                Row(
                    Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(10.dp)).background(ZunoColors.surfaceSunken).padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Recommended", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                    Text(Num.compact(rec), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ZunoColors.textPrimary)
                    Box(Modifier.weight(1f))
                    Text("Your team", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                    Text(Num.compact(myPower), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = if (strong) ZunoColors.feedbackSuccessSoft else ZunoColors.feedbackDangerSoft)
                    ZIcon(if (strong) IconPaths.CHECK else IconPaths.ALERT, 16.dp, stroke = if (strong) ZunoColors.feedbackSuccessSoft else ZunoColors.feedbackDangerSoft, strokeWidth = 3f)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    bestCounter(spec.enemies.map { it.genome.element })?.let { (el, target) ->
                        val chip = RoundedCornerShape(999.dp)
                        Box(Modifier.height(28.dp).clip(chip).background(el.color()).pressable {
                            toast.show("${target.label} Shapes take +30% damage from ${el.label}." + (s.leader?.takeIf { it.genome.element == el }?.let { " Your ${el.label} ${it.genome.shapeClass.label} leads the team." } ?: ""))
                        }.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            Text("Bring ${el.label} · +30% vs ${target.label}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.surfaceBase)
                        }
                    }
                    spec.modifiers.forEach { m ->
                        val chip = RoundedCornerShape(999.dp)
                        Row(
                            Modifier.height(28.dp).clip(chip).background(Color(0xFF2A0D1C)).border(1.dp, Color(0x99FF8A4C), chip).pressable { toast.show("${m.label}: ${m.text}") }.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            ZIcon(IconPaths.FLAME, 13.dp, fill = Color(0xFFFF8A4C))
                            Text(m.label, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFFFFB48F), maxLines = 1)
                        }
                    }
                }
            }
            Column(
                Modifier.align(Alignment.TopEnd).offset((-24).dp, 64.dp).width(352.dp).height(228.dp).clip(panel).background(Color(0xD9121933)).border(1.dp, Color.White.copy(alpha = 0.08f), panel).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                SectionLabel("STAR GOALS")
                spec.goals.forEachIndexed { i, g ->
                    Row(Modifier.height(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ZIcon(com.zunogen.shapelegends.ui.components.IconSpec(listOf(IconPart(IconPaths.STAR, fill = if (i < stars) ZunoColors.feedbackReward else Color.White.copy(alpha = 0.14f), stroke = ZunoColors.feedbackReward, strokeWidth = 1.4f))), 18.dp)
                        Text(g.text, fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textPrimary)
                    }
                }
                SectionLabel("REWARDS")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val items = spec.reward.copy(seasonXp = 0).items().take(3)
                    items.forEach { (c, n) -> RewardTile(c, if (c == com.zunogen.shapelegends.ui.components.Currency.Xp) "${Num.compact(n)} XP" else Num.compact(n), Modifier.weight(1f)) }
                    val fc = spec.firstClear.items().firstOrNull { it.first == com.zunogen.shapelegends.ui.components.Currency.Cores } ?: spec.firstClear.items().firstOrNull()
                    if (fc != null) RewardTile(fc.first, Num.compact(fc.second), Modifier.weight(1f).let { if (first) it else it }, highlight = first, badge = if (first) "1ST CLEAR" else null)
                }
                Row(Modifier.height(30.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val sw = RoundedCornerShape(999.dp)
                    Box(
                        Modifier.width(40.dp).height(22.dp).clip(sw).background(if (boostOn) ZunoColors.feedbackSuccess else ZunoColors.disabledFill)
                            .pressable(role = Role.Switch, label = if (canToggle) "Boost ${if (boostOn) "on" else "off"}" else "Boost, unlocks after ${b.campaign.boostAfterLosses} losses", cue = { it.toggle() }) {
                                when {
                                    boostReady -> scope.launch { app.store.update { GameLogic.setBoost(it, stage, !boostOn) } }
                                    boostItems > 0 -> scope.launch { app.store.update { GameLogic.setBoostItem(it, stage, !boostOn) } }
                                    else -> toast.show("Lose ${b.campaign.boostAfterLosses - losses} more time(s) here to unlock a free +10% Boost, or get Boost items in the Shop.")
                                }
                            },
                    ) {
                        Box(Modifier.offset(if (boostOn) 21.dp else 3.dp, 3.dp).size(16.dp).clip(sw).background(if (canToggle) Color.White else ZunoColors.textDisabled))
                    }
                    Text(
                        when {
                            boostReady -> "Free Boost +10% stats ${if (boostOn) "on" else "available"}"
                            boostItems > 0 -> if (boostOn) "Boost +10% on · uses 1 of $boostItems at start" else "Use a Boost +10% item ($boostItems left)"
                            else -> "Free +10% Boost after ${b.campaign.boostAfterLosses} losses (${losses.coerceAtMost(b.campaign.boostAfterLosses)}/${b.campaign.boostAfterLosses})"
                        },
                        fontFamily = Rubik, fontSize = 12.sp, color = if (canToggle) ZunoColors.feedbackSuccessSoft else ZunoColors.textSecondary, maxLines = 1,
                    )
                }
            }
            Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 304.dp).fillMaxWidth().height(44.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val canSweep = stars >= b.campaign.sweepStars
                ZButton(
                    if (canSweep) "Sweep · $sweepLeft" else "Sweep", {
                        if (sweepLeft > 0) {
                            fx.claim()
                            scope.launch { app.store.update { GameLogic.sweep(it, stage, app.time.localDay(), app.time.weekKey(), b) } }
                            toast.show("Swept ${spec.label}: " + spec.reward.copy(seasonXp = 0).items().joinToString(", ") { (c, n) -> "+${Num.compact(n)} ${c.label}" })
                        } else toast.show("You have no Sweep Tickets. Find them in chests and Shop deals.")
                    },
                    Modifier.width(130.dp), kind = if (canSweep) ButtonKind.Secondary else ButtonKind.Ghost, fontSize = 13.sp, enabled = canSweep,
                    onDisabledClick = { toast.show("Clear this stage with 3 stars to unlock Sweep.") },
                    leading = if (!canSweep) ({ ZIcon(IconPaths.LOCK, 14.dp, stroke = ZunoColors.textLabel) }) else null,
                )
                ZButton("Edit team", onTeam, Modifier.width(140.dp), kind = ButtonKind.Secondary, fontSize = 14.sp)
                Box(Modifier.weight(1f))
                ZButton("BATTLE", onBattle, Modifier.width(240.dp), fontSize = 20.sp, display = true)
            }
        }
    }
}

private val AURA = mapOf(
    Element.Fire to ("Burning aura" to "Its hits leave a Burn that lasts longer."),
    Element.Water to ("Tidal guard" to "Its hits Soak you and slow your steps."),
    Element.Earth to ("Stone hide" to "Its heavy hits Stagger you for longer."),
    Element.Air to ("Gale force" to "Its skills blow you back across the arena."),
    Element.Light to ("Radiant core" to "It heals while its Radiance shines."),
    Element.Shadow to ("Soul drain" to "It drains HP from every skill hit."),
)

/** S37 · Boss intro. */
@Composable
fun BossIntroScreen(stage: Long, onBack: () -> Unit, onFight: () -> Unit) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val spec = remember(stage, s.installSalt) { StageGenerator.generate(stage, s.installSalt, b) }
    val boss = spec.enemies.first()
    val g = boss.genome
    val ec = g.element.color()
    val word = ShapeData.EPI_C.getValue(g.shapeClass.label)[g.epithetClass]
    val chapterName = spec.chapterName
    val title = "$word of ${if (chapterName.startsWith("The ")) chapterName else "the $chapterName"}"
    val ratio = spec.targetPower.toDouble() / s.teamPower(b).coerceAtLeast(1)
    val threat = when { ratio < 0.7 -> 1; ratio < 0.9 -> 2; ratio < 1.1 -> 3; ratio < 1.4 -> 4; else -> 5 }
    val counter = Element.entries.first { it.beats(g.element) }
    val traits = listOf(AURA.getValue(g.element), "Boss" to "Bigger and tougher than it looks: +8% stats.") + spec.modifiers.map { it.label to it.text }
    Box(Modifier.fillMaxSize().screenBackground(Color(0xFF0B0508), Glow(600f, 190f, 320f, 260f, ec.copy(alpha = 0.55f), Color.Transparent))) {
        DesignDecor(listOf(
            IconPart("M-400 300 L1200 110 L1200 146 L-400 336 Z", fill = ec, alpha = 0.18f),
            IconPart("M-400 320 L1200 130 L1200 136 L-400 326 Z", fill = Color(0xFFFFD166), alpha = 0.5f),
        ))
        DesignStage {
            DesignDecor(listOf(IconPart("M480 190 A130 130 0 1 0 740 190 A130 130 0 1 0 480 190 Z", stroke = ec, strokeWidth = 2f, alpha = 0.3f)))
            ShapeFighter(g, 250.dp, Modifier.align(Alignment.TopEnd).offset((-70).dp, 60.dp), pose = Pose.Attack, flip = true, animate = true)
            Column(Modifier.offset(32.dp, 30.dp).width(420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.height(24.dp).clip(RoundedCornerShape(6.dp)).background(ZunoColors.feedbackDanger).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                    Text("BOSS · STAGE ${spec.label}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 3.sp, color = Color.White)
                }
                Text(g.name, style = TextStyle(fontFamily = RussoOne, fontSize = 38.sp, lineHeight = 44.sp, color = ZunoColors.textPrimary))
                Text(title, fontFamily = Rubik, fontSize = 15.sp, color = ec.copy(alpha = 0.85f))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tag(g.element.label, ec, height = 24.dp)
                    Tag("${g.shapeClass.label} · Lv ${Num.compact(boss.level.toLong())}", ZunoColors.surfaceRaised2, ZunoColors.textPrimary, height = 24.dp, border = Color.White.copy(alpha = 0.16f), weight = FontWeight.SemiBold)
                    Text("Threat", Modifier.padding(start = 6.dp), fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = ZunoColors.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { repeat(5) { i -> ZIcon(IconPaths.FLAME, 14.dp, fill = if (i < threat) Color(0xFFFF5A36) else Color.White.copy(alpha = 0.2f)) } }
                }
                Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    traits.take(3).forEach { (name, text) ->
                        val r = RoundedCornerShape(12.dp)
                        Row(Modifier.fillMaxWidth().clip(r).background(Color(0xBF0B1020)).border(1.dp, ec.copy(alpha = 0.35f), r).padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(name, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ec.copy(alpha = 0.9f), maxLines = 1)
                            Text(text, fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSoft)
                        }
                    }
                }
                Text("Tip: ${counter.label} beats ${g.element.label}. Lead with a ${counter.label} Shape.", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
            }
            Row(Modifier.offset(32.dp, 300.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ZButton("Back", onBack, Modifier.width(120.dp), kind = ButtonKind.Secondary, fontSize = 14.sp)
                ZButton("FIGHT", onFight, Modifier.width(220.dp), kind = ButtonKind.Alert, fontSize = 20.sp, display = true, glow = false)
            }
        }
    }
}

