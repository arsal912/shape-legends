package com.zunogen.shapelegends.feature.campaign

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.LocalApp
import com.zunogen.shapelegends.game.util.localDay
import com.zunogen.shapelegends.audio.Cue
import com.zunogen.shapelegends.feature.common.DesignStage
import com.zunogen.shapelegends.feature.common.Derived
import com.zunogen.shapelegends.feature.common.items
import com.zunogen.shapelegends.feature.common.saveState
import com.zunogen.shapelegends.game.content.StageGenerator
import com.zunogen.shapelegends.game.model.Formulas
import com.zunogen.shapelegends.game.model.Pose
import com.zunogen.shapelegends.game.save.GameLogic
import com.zunogen.shapelegends.game.util.Num
import com.zunogen.shapelegends.ui.components.ButtonKind
import com.zunogen.shapelegends.ui.components.Currency
import com.zunogen.shapelegends.ui.components.DesignDecor
import com.zunogen.shapelegends.ui.components.Glow
import com.zunogen.shapelegends.ui.components.IconPart
import com.zunogen.shapelegends.ui.components.IconPaths
import com.zunogen.shapelegends.ui.components.IconSpec
import com.zunogen.shapelegends.ui.components.RewardTile
import com.zunogen.shapelegends.ui.components.SectionLabel
import com.zunogen.shapelegends.ui.components.ZButton
import com.zunogen.shapelegends.ui.components.ZIcon
import com.zunogen.shapelegends.ui.components.screenBackground
import com.zunogen.shapelegends.ui.components.pressable
import com.zunogen.shapelegends.ui.fighter.ShapeFighter
import com.zunogen.shapelegends.ui.theme.LocalReduceMotion
import com.zunogen.shapelegends.ui.theme.RussoOne
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoBrush
import com.zunogen.shapelegends.ui.theme.ZunoColors
import com.zunogen.shapelegends.ui.theme.color
import kotlinx.coroutines.delay

interface ResultNav {
    fun home(); fun replay(); fun upgrade(shapeId: Long); fun next(stage: Long); fun levelUp(); fun editTeam(); fun howToPlay(); fun defeatTips(); fun victory()
    /** Back to the hub of a mode (Tower, Arena, Challenges) after its battle. */
    fun modeHub(mode: String)
}

private val STAR_PATH = IconPaths.STAR

/** S33 · Victory: stars, goals, rewards, account XP, next stage. */
@Composable
fun VictoryScreen(nav: ResultNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val r = s.lastResult ?: run { nav.home(); return }
    val stageIdx = r.key.toLongOrNull() ?: 0
    val spec = remember(r.id) { if (r.mode == "campaign") StageGenerator.generate(stageIdx, s.installSalt, b) else null }
    val mvp = s.leader
    val reduce = com.zunogen.shapelegends.feature.common.skipRewardAnims()
    val starAnim = remember { List(3) { Animatable(if (reduce) 1f else 0f) } }
    var rate by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    LaunchedEffect(r.id) {
        if (!reduce) for (i in 0 until r.stars) {
            delay(if (i == 0) 100 else 250)
            app.audio.play(listOf(Cue.Star1, Cue.Star2, Cue.Star3)[i])
            starAnim[i].animateTo(1f, tween(350, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)))
        }
        // S96: after a 3-star boss win, at most once every 60 days.
        val day = app.time.localDay()
        if (spec?.boss == true && r.stars == 3 && com.zunogen.shapelegends.game.save.GameLogic.ratePromptDue(app.store.current, day)) {
            delay(1200)
            app.store.update { com.zunogen.shapelegends.game.save.GameLogic.markRatePrompt(it, day) }
            rate = true
        }
    }
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(144f, 200f, 260f, 220f, Color(0xFF3A2A08)))) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(144f * density, 200f * density)
            for (i in 0 until 20) rotate(i * 18f, c) { drawArc(ZunoColors.feedbackReward.copy(alpha = 0.08f), -4.5f, 9f, true, topLeft = Offset(c.x - size.width, c.y - size.width), size = androidx.compose.ui.geometry.Size(size.width * 2, size.width * 2)) }
        }
        DesignStage {
            DesignDecor(listOf(
                IconPart("M34 318 A110 18 0 1 0 254 318 A110 18 0 1 0 34 318 Z", fill = ZunoColors.surfaceRaised),
                IconPart("M34 314 A110 18 0 1 0 254 314 A110 18 0 1 0 34 314 Z", stroke = ZunoColors.feedbackReward, strokeWidth = 2f, alpha = 0.6f),
            ), center = false)
            mvp?.let { ShapeFighter(it.genome, 180.dp, Modifier.offset(54.dp, 132.dp), pose = Pose.Victory, animate = true, skin = it.skin) }
            Column(Modifier.offset(24.dp, 20.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("MVP", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 2.sp, color = ZunoColors.feedbackRewardSoft)
                mvp?.let { Text(it.genome.name, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, color = ZunoColors.textPrimary) }
                Text("${r.hits} hits · ${Num.compact(r.damage)} damage", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
            }
            Column(Modifier.align(Alignment.TopEnd).offset((-24).dp, 22.dp).width(486.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("VICTORY", style = TextStyle(fontFamily = RussoOne, fontSize = 40.sp, lineHeight = 44.sp, color = ZunoColors.feedbackReward, shadow = Shadow(Color(0xFF7A4E00), Offset(0f, 6f), 0f)))
                    Text(
                        when {
                            spec != null -> "Stage ${spec.label} cleared"
                            r.mode == "tower" -> "${r.title} cleared"
                            r.mode == "arena" -> "Arena win ${r.title}"
                            r.title.isNotEmpty() -> "${r.title} won"
                            else -> "Battle won"
                        },
                        Modifier.padding(bottom = 8.dp), fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = ZunoColors.textPrimary, maxLines = 1,
                    )
                    if (r.firstClear) Box(Modifier.padding(bottom = 8.dp).height(22.dp).clip(RoundedCornerShape(6.dp)).background(ZunoColors.feedbackReward).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                        Text(if (r.mode == "tower") "MILESTONE" else "FIRST CLEAR", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = ZunoColors.feedbackRewardInk)
                    }
                }
                if (spec == null) ModeSummary(r, s, b)
                else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (i in 0..2) {
                            val got = i < r.stars
                            val k = if (got) starAnim[i].value else 1f
                            Box(Modifier.size(44.dp).graphicsLayer { val sc = if (got) 1.6f - 0.6f * k else 1f; scaleX = sc; scaleY = sc; alpha = if (got) k else 1f }) {
                                ZIcon(IconSpec(listOf(IconPart(STAR_PATH, fill = if (got) ZunoColors.feedbackReward else Color.White.copy(alpha = 0.14f), stroke = Color(0xFF7A4E00), strokeWidth = 1.2f))), 44.dp)
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        spec?.goals?.forEachIndexed { i, g ->
                            val met = r.goals.getOrElse(i) { false }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ZIcon(if (met) IconPaths.CHECK else IconPaths.CLOSE, 14.dp, stroke = if (met) ZunoColors.feedbackSuccessSoft else ZunoColors.feedbackDangerSoft, strokeWidth = 3f)
                                Text(goalResult(g, r), fontFamily = Rubik, fontSize = 13.sp, color = if (met) ZunoColors.textPrimary else ZunoColors.textSecondary)
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val items = r.reward.copy(seasonXp = 0).items()
                    val fc = setOf(Currency.Cores, Currency.Gems)
                    val base = items.filter { it.first !in fc }.take(3)
                    val first = items.filter { it.first in fc }
                    (base + first).take(4).forEach { (c, n) ->
                        RewardTile(c, "+${Num.compact(n)}", Modifier.weight(1f), label = c.label, highlight = c in fc && r.firstClear, iconSize = 26.dp, height = 58.dp)
                    }
                }
                Row(Modifier.height(34.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val need = Formulas.playerXpToNext(s.profile.level, b)
                    Text(if (r.playerLevelUp) "Lv ${r.fromLevel} → ${r.newPlayerLevel}" else "Lv ${s.profile.level}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.brandMint)
                    com.zunogen.shapelegends.ui.components.Bar(if (r.playerLevelUp) 1f else s.profile.xp.toFloat() / need, Modifier.weight(1f), height = 8.dp, fill = ZunoBrush.xp)
                    if (r.playerLevelUp) ZButton("LEVEL UP! See rewards", nav::levelUp, height = 34.dp, radius = 10.dp, kind = ButtonKind.Reward, fontSize = 12.sp, glow = false)
                    else Text("${Num.compact(s.profile.xp)} / ${Num.compact(need)} XP", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                }
                Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ZButton("Home", nav::home, Modifier.width(92.dp), kind = ButtonKind.Secondary, fontSize = 14.sp)
                    if (spec != null) ZButton("Replay", nav::replay, Modifier.width(92.dp), kind = ButtonKind.Secondary, fontSize = 14.sp)
                    val up = RoundedCornerShape(14.dp)
                    Box(Modifier.width(100.dp).height(44.dp).clip(up).background(Color(0xFF0E2A33)).border(1.dp, Color(0x805EEAD4), up)
                        .pressable { mvp?.let { nav.upgrade(it.id) } }, contentAlignment = Alignment.Center) {
                        Text("Upgrade", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ZunoColors.brandMint)
                    }
                    if (spec != null) ZButton("Next stage · ${Derived.stageLabel(s.campaign.next, b)}", { nav.next(s.campaign.next) }, Modifier.weight(1f), fontSize = 15.sp,
                        leading = null)
                    else when (r.mode) {
                        "tower" -> ZButton("Next floor · ${s.tower.next}", { nav.modeHub("tower") }, Modifier.weight(1f), fontSize = 15.sp)
                        "arena" -> ZButton("Back to Arena", { nav.modeHub("arena") }, Modifier.weight(1f), fontSize = 15.sp)
                        "challenge" -> ZButton("Back to Challenges", { nav.modeHub("challenge") }, Modifier.weight(1f), fontSize = 15.sp)
                        else -> Unit
                    }
                }
            }
        }
        if (rate) RatePrompt(mvp?.genome, mvp?.skin ?: 0) { rate = false }
    }
}

/** Victory line for modes without star goals: rating change, floor record or challenge progress. */
@Composable
private fun ModeSummary(r: com.zunogen.shapelegends.game.save.BattleRecord, s: com.zunogen.shapelegends.game.save.SaveState, b: com.zunogen.shapelegends.game.balance.Balance) {
    val text = when (r.mode) {
        "arena" -> "Rating ${Num.full(r.ratingFrom.toLong())} → ${Num.full(r.ratingTo.toLong())} (+${r.ratingTo - r.ratingFrom}) · ${com.zunogen.shapelegends.game.content.ArenaGenerator.rank(r.ratingTo, b).name}"
        "tower" -> "Best floor ${Num.full(s.tower.best)} · next up: floor ${Num.full(s.tower.next)}"
        "challenge" -> when {
            r.key.startsWith("w:") -> "Gauntlet: ${com.zunogen.shapelegends.game.save.ChallengeLogic.weeklyStep(s, r.key)} of ${b.challenges.weeklyBosses} bosses beaten"
            r.key.startsWith("t:") -> "Trial best: ${com.zunogen.shapelegends.game.save.ChallengeLogic.trialBest(s, r.key)?.let { Num.timer(it) } ?: "—"} · this run ${Num.timer(r.durationSec.toLong())}"
            r.reward.coins == 0L && r.reward.gems == 0L && r.reward.cores == 0L -> "Already completed today, so no reward this time."
            else -> "Challenge complete. Come back tomorrow for new ones."
        }
        else -> "Won in ${r.durationSec} seconds"
    }
    Text(text, Modifier.height(44.dp).wrapContentHeight(Alignment.CenterVertically), fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = ZunoColors.textSoft)
}

private fun goalResult(g: com.zunogen.shapelegends.game.content.Goal, r: com.zunogen.shapelegends.game.save.BattleRecord): String = when (g.kind) {
    com.zunogen.shapelegends.game.content.GoalKind.Win -> "Won the battle"
    com.zunogen.shapelegends.game.content.GoalKind.HpAbove -> "Finished with ${r.hpPercent}% team HP"
    com.zunogen.shapelegends.game.content.GoalKind.MaxTags -> "Used ${r.tags} tag${if (r.tags == 1) "" else "s"}"
    com.zunogen.shapelegends.game.content.GoalKind.UnderTime -> "Won in ${r.durationSec} seconds"
    com.zunogen.shapelegends.game.content.GoalKind.PerfectGuards -> "${r.perfectGuards} Perfect Guard${if (r.perfectGuards == 1) "" else "s"}"
    com.zunogen.shapelegends.game.content.GoalKind.Combo -> "Best combo: ${r.maxCombo} hits"
    com.zunogen.shapelegends.game.content.GoalKind.UseUltimate -> if (r.ultimates > 0) "Used your Ultimate" else "Ultimate not used"
    com.zunogen.shapelegends.game.content.GoalKind.NoKo -> g.text
}

/** S34 · Defeat: what went wrong and three ways to win next time. */
@Composable
fun DefeatScreen(nav: ResultNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val r = s.lastResult ?: run { nav.home(); return }
    val stageIdx = r.key.toLongOrNull() ?: 0
    val spec = remember(r.id) { if (r.mode == "campaign") StageGenerator.generate(stageIdx, s.installSalt, b) else null }
    val lead = s.leader
    val losses = s.campaign.losses[stageIdx] ?: 0
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(130f, 210f, 240f, 220f, Color(0xFF2A1A2E)))) {
        DesignStage {
            DesignDecor(listOf(IconPart("M30 318 A100 16 0 1 0 230 318 A100 16 0 1 0 30 318 Z", fill = ZunoColors.surfaceRaised)), center = false)
            lead?.let { ShapeFighter(it.genome, 160.dp, Modifier.offset(50.dp, 140.dp).graphicsLayer { alpha = 0.9f }, pose = Pose.Hurt, skin = it.skin) }
            Column(Modifier.align(Alignment.TopEnd).offset((-24).dp, 22.dp).width(520.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(if (r.outcome == "draw") "DRAW" else "DEFEATED", style = TextStyle(fontFamily = RussoOne, fontSize = 36.sp, lineHeight = 40.sp, color = ZunoColors.feedbackDangerSoft, shadow = Shadow(Color(0xFF5C1608), Offset(0f, 6f), 0f)))
                    Text("${spec?.let { "Stage ${it.label} · " } ?: r.title.takeIf { it.isNotEmpty() }?.let { "$it · " } ?: ""}the enemy kept ${r.enemyHpPercent}% HP", Modifier.padding(bottom = 6.dp), fontFamily = Rubik, fontSize = 14.sp, color = ZunoColors.textSoft)
                }
                val insight = spec?.modifiers?.firstOrNull()?.let { "${it.label} was in play: ${it.text}" }
                    ?: spec?.let { sp -> val best = bestCounter(sp.enemies.map { it.genome.element }); if (best != null && s.teamShapes.none { it.genome.element == best.first }) "No ${best.first.label} Shape in your team. ${best.first.label} hits ${best.second.label} for +30%." else null }
                    ?: if (s.teamPower(b) < (spec?.targetPower ?: 0)) "Your team power ${Num.compact(s.teamPower(b))} is below the recommended ${Num.compact(spec?.targetPower ?: 0)}." else "Close fight. Chain combos and guard just before hits."
                val box = RoundedCornerShape(14.dp)
                Row(Modifier.fillMaxWidth().clip(box).background(Color(0x1AEF4444)).border(1.dp, Color(0x59EF4444), box).padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ZIcon(IconPaths.FLAME, 22.dp, fill = Color(0xFFFF8A4C))
                    Text(insight, fontFamily = Rubik, fontSize = 13.sp, lineHeight = 18.sp, color = ZunoColors.textPrimary)
                }
                SectionLabel("TRY THIS", Modifier.padding(top = 2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val lv = lead?.level ?: 1
                    TipCard("Level up your lead", "Lv $lv → ${lv + 1} costs ${Num.full(Formulas.levelCost(lv, 1, b))} Coins.", "Level up") { lead?.let { nav.upgrade(it.id) } }
                    val best = spec?.let { sp -> bestCounter(sp.enemies.map { it.genome.element }) }
                    TipCard(if (best != null) "Swap in ${best.first.label}" else "Change your team", if (best != null) "${best.first.label} hits ${best.second.label} for +30% damage." else "Mix elements to cover more matchups.", "Edit team", nav::editTeam)
                    TipCard("Keep moving", "Dash between combos and tap Guard just before hits.", "How to play", nav::howToPlay)
                }
                Text(
                    when {
                        r.mode == "arena" -> "Rating ${Num.full(r.ratingFrom.toLong())} → ${Num.full(r.ratingTo.toLong())} (${r.ratingTo - r.ratingFrom}). Pick an easier opponent or power up your team."
                        r.mode != "campaign" -> "Attempts are free here. Upgrade your team and try again."
                        losses >= b.campaign.boostAfterLosses -> "A free +10% Boost is unlocked for this stage. Turn it on in Stage detail."
                        else -> "Lose ${b.campaign.boostAfterLosses - losses} more time${if (b.campaign.boostAfterLosses - losses == 1) "" else "s"} here and a free +10% Boost unlocks for this stage."
                    },
                    fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ZButton("Home", nav::home, Modifier.width(100.dp), kind = ButtonKind.Secondary, fontSize = 14.sp)
                    ZButton("Edit team", nav::editTeam, Modifier.width(120.dp), kind = ButtonKind.Secondary, fontSize = 14.sp)
                    if (r.mode == "arena") ZButton("BACK TO ARENA", { nav.modeHub("arena") }, Modifier.weight(1f), fontSize = 18.sp, display = true)
                    else ZButton("RETRY", nav::replay, Modifier.weight(1f), fontSize = 18.sp, display = true)
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.TipCard(title: String, body: String, cta: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(Modifier.weight(1f).height(110.dp).clip(shape).background(ZunoColors.surfaceRaised).border(1.dp, Color.White.copy(alpha = 0.08f), shape).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ZunoColors.textPrimary, maxLines = 1)
        Text(body, Modifier.weight(1f), fontFamily = Rubik, fontSize = 12.sp, lineHeight = 16.sp, color = ZunoColors.textSecondary)
        val b = RoundedCornerShape(10.dp)
        Box(Modifier.fillMaxWidth().height(32.dp).clip(b).background(Color(0xFF0E2A33)).border(1.dp, Color(0x805EEAD4), b)
            .pressable(onClick = onClick), contentAlignment = Alignment.Center) {
            Text(cta, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.brandMint)
        }
    }
}

/** S35 · Time up: total HP decides the winner. */
@Composable
fun TimeUpScreen(nav: ResultNav) {
    val s = saveState() ?: return
    val r = s.lastResult ?: run { nav.home(); return }
    val won = r.outcome == "win"
    val app = LocalApp.current
    val spec = remember(r.id) { r.key.toLongOrNull()?.let { if (r.mode == "campaign") StageGenerator.generate(it, s.installSalt, app.balance) else null } }
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(400f, 160f, 380f, 200f, Color(0xFF1E1A52)))) {
        DesignStage {
            Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ZIcon(IconSpec(listOf(IconPart("M12 7 V12 L15 15", stroke = ZunoColors.textPrimary, strokeWidth = 2.2f), IconPart("M3 12 A9 9 0 1 0 21 12 A9 9 0 1 0 3 12 Z", stroke = ZunoColors.feedbackWarning, strokeWidth = 2.2f))), 44.dp)
                Text("TIME UP", style = TextStyle(fontFamily = RussoOne, fontSize = 40.sp, lineHeight = 44.sp, color = ZunoColors.textPrimary))
                Text("When the timer runs out, the team with more total HP wins.", fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSecondary)
            }
            Row(Modifier.padding(start = 60.dp, end = 60.dp, top = 134.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                SideCard("YOUR TEAM", r.hpPercent, won, s.teamShapes.map { it.genome }, false, ZunoColors.brandLilac)
                SideCard("ENEMY", r.enemyHpPercent, !won && r.outcome != "draw", r.enemies.ifEmpty { spec?.enemies?.map { it.genome }.orEmpty() }, true, Color(0xFFFFB48F))
            }
            Text(
                when (r.outcome) { "win" -> "You win on HP: ${r.hpPercent}% vs ${r.enemyHpPercent}%"; "draw" -> "A perfect tie. No winner this time."; else -> "The enemy wins on HP: ${r.enemyHpPercent}% vs ${r.hpPercent}%" },
                Modifier.fillMaxWidth().padding(top = 274.dp), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 15.sp, textAlign = TextAlign.Center,
                color = if (won) ZunoColors.feedbackSuccessSoft else ZunoColors.feedbackDangerSoft,
            )
            Row(Modifier.align(Alignment.TopCenter).padding(top = 302.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (won) ZButton("CONTINUE", nav::victory, Modifier.width(240.dp), fontSize = 18.sp, display = true)
                else {
                    ZButton("Home", nav::home, Modifier.width(140.dp), kind = ButtonKind.Secondary, fontSize = 14.sp)
                    ZButton("See tips", nav::defeatTips, Modifier.width(140.dp), kind = ButtonKind.Secondary, fontSize = 14.sp)
                    ZButton("RETRY", nav::replay, Modifier.width(180.dp), fontSize = 18.sp, display = true)
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.SideCard(label: String, pct: Int, winner: Boolean, team: List<com.zunogen.shapelegends.game.procgen.Genome>, flip: Boolean, labelColor: Color) {
    val shape = RoundedCornerShape(16.dp)
    Column(Modifier.weight(1f).clip(shape).background(Color(0xE6121933)).border(2.dp, if (winner) ZunoColors.feedbackSuccess else Color.White.copy(alpha = 0.12f), shape).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 1.sp, color = labelColor)
            Text("$pct%", style = TextStyle(fontFamily = RussoOne, fontSize = 26.sp, color = if (winner) ZunoColors.feedbackSuccessSoft else ZunoColors.textPrimary))
        }
        com.zunogen.shapelegends.ui.components.Bar(pct / 100f, if (winner) ZunoColors.feedbackSuccess else ZunoColors.feedbackDangerSoft, Modifier.fillMaxWidth(), height = 14.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            team.forEach { g ->
                val c = RoundedCornerShape(999.dp)
                Box(Modifier.size(40.dp).clip(c).background(ZunoColors.surfaceRaised2).border(2.dp, g.element.color(), c), contentAlignment = Alignment.TopCenter) {
                    ShapeFighter(g, 46.dp, Modifier.requiredSize(46.dp, 50.6.dp), flip = flip, showShadow = false)
                }
            }
        }
    }
}

/** S36 · Account level up and its perks. */
@Composable
fun LevelUpScreen(onNice: () -> Unit) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val r = s.lastResult
    val to = r?.newPlayerLevel?.takeIf { it > 0 } ?: s.profile.level
    val from = r?.fromLevel?.takeIf { it in 1 until to } ?: (to - 1).coerceAtLeast(1)
    val perks = (from + 1..to).map { GameLogic.perksFor(it, app.balance) }
    val gems = perks.sumOf { it.gems }
    val slots = perks.sumOf { it.slots }
    val titles = perks.mapNotNull { it.title }
    val skip = com.zunogen.shapelegends.feature.common.skipRewardAnims()
    val pop = remember { Animatable(if (skip) 1f else 0.6f) }
    LaunchedEffect(Unit) { app.audio.play(Cue.LevelUp); pop.animateTo(1f, tween(500, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))) }
    Box(Modifier.fillMaxSize().background(ZunoColors.surfaceNight)) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2, 150f * density)
            for (i in 0 until 22) rotate(i * 16f, c) { drawArc(ZunoColors.brandMint.copy(alpha = 0.08f), -4f, 8f, true, topLeft = Offset(c.x - size.width, c.y - size.width), size = androidx.compose.ui.geometry.Size(size.width * 2, size.width * 2)) }
        }
        DesignStage {
            val shape = RoundedCornerShape(22.dp)
            Column(
                Modifier.align(Alignment.TopCenter).padding(top = 20.dp).width(420.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = pop.value }
                    .shadow(30.dp, shape, ambientColor = ZunoColors.brandMint, spotColor = ZunoColors.brandMint)
                    .clip(shape).background(Brush.verticalGradient(listOf(ZunoColors.surfaceRaised2, ZunoColors.surfaceRaised))).border(2.dp, ZunoColors.brandMint, shape)
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("LEVEL UP!", style = TextStyle(fontFamily = RussoOne, fontSize = 32.sp, lineHeight = 36.sp, color = ZunoColors.feedbackReward, shadow = Shadow(Color(0xFF7A4E00), Offset(0f, 6f), 0f)))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    val c = RoundedCornerShape(999.dp)
                    Box(Modifier.size(44.dp).clip(c).background(ZunoColors.surfaceRaised2).border(2.dp, ZunoColors.textDisabled, c), contentAlignment = Alignment.Center) {
                        Text("$from", style = TextStyle(fontFamily = RussoOne, fontSize = 20.sp, color = ZunoColors.textSecondary))
                    }
                    ZIcon(IconPaths.NEXT, 24.dp, stroke = ZunoColors.brandMint, strokeWidth = 3f)
                    Box(Modifier.size(56.dp).clip(c).background(Brush.radialGradient(listOf(Color(0xFF67E8F9), Color(0xFF0891B2)))).border(3.dp, Color.White, c), contentAlignment = Alignment.Center) {
                        Text("$to", style = TextStyle(fontFamily = RussoOne, fontSize = 28.sp, color = Color.White))
                    }
                }
                SectionLabel("YOU GOT")
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Perk(com.zunogen.shapelegends.ui.components.Currency.Gems.icon, "+${Num.full(gems)} Gems")
                    if (slots > 0) Perk(IconSpec(listOf(IconPart(IconPaths.GRID, fill = ZunoColors.brandLilac, stroke = Color(0xFF4C1D95), strokeWidth = 1.2f))), "+$slots Shape inventory slots")
                    titles.forEach { Perk(IconSpec(listOf(IconPart(IconPaths.STAR, fill = ZunoColors.feedbackReward, stroke = Color(0xFF7A4E00), strokeWidth = 1.2f))), "New profile title: $it") }
                }
                ZButton("NICE!", onNice, Modifier.padding(top = 2.dp).width(200.dp), fontSize = 18.sp, display = true)
            }
        }
    }
}

@Composable
private fun Perk(icon: IconSpec, text: String) {
    Row(Modifier.fillMaxWidth().height(30.dp).clip(RoundedCornerShape(10.dp)).background(ZunoColors.surfaceSunken).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ZIcon(icon, 18.dp)
        Text(text, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ZunoColors.textPrimary)
    }
}

