package com.zunogen.shapelegends.feature.season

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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.AppContainer
import com.zunogen.shapelegends.LocalApp
import com.zunogen.shapelegends.feature.common.DesignStage
import com.zunogen.shapelegends.feature.common.saveState
import com.zunogen.shapelegends.feature.home.SeasonEmblem
import com.zunogen.shapelegends.game.balance.RewardSpec
import com.zunogen.shapelegends.game.content.SeasonGenerator
import com.zunogen.shapelegends.game.content.SeasonSpec
import com.zunogen.shapelegends.game.procgen.GenomeGenerator
import com.zunogen.shapelegends.game.save.SeasonLogic
import com.zunogen.shapelegends.game.util.Num
import com.zunogen.shapelegends.game.util.localDay
import com.zunogen.shapelegends.game.util.secondsToMidnight
import com.zunogen.shapelegends.ui.components.Badge
import com.zunogen.shapelegends.ui.components.Bar
import com.zunogen.shapelegends.ui.components.ButtonKind
import com.zunogen.shapelegends.ui.components.Currency
import com.zunogen.shapelegends.ui.components.Glow
import com.zunogen.shapelegends.ui.components.IconPart
import com.zunogen.shapelegends.ui.components.IconPaths
import com.zunogen.shapelegends.ui.components.IconSpec
import com.zunogen.shapelegends.ui.components.LocalFeedback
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
import com.zunogen.shapelegends.ui.theme.tint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

interface SeasonNav { fun back(); fun home(); fun pass(); fun missions(); fun rivals(); fun inbox(); fun newSeason() }

private fun seasonStartMillis(app: AppContainer, spec: SeasonSpec): Long =
    java.time.LocalDate.ofEpochDay(spec.startDay).atStartOfDay(app.time.zone()).toInstant().toEpochMilli()

/** Fractional days since the season started; drives the rival board. */
fun seasonDays(app: AppContainer, spec: SeasonSpec): Double = (app.time.now() - seasonStartMillis(app, spec)) / 86_400_000.0

private fun secondsLeft(app: AppContainer, spec: SeasonSpec): Long {
    val end = java.time.LocalDate.ofEpochDay(spec.endDay).atStartOfDay(app.time.zone()).toInstant().toEpochMilli()
    return ((end - app.time.now()) / 1000).coerceAtLeast(0)
}

private fun span(seconds: Long): String {
    val d = seconds / 86_400; val h = (seconds % 86_400) / 3600; val m = (seconds % 3600) / 60
    return if (d > 0) "${d}d ${h}h" else if (h > 0) "${h}h ${m}m" else "${m}m"
}

/** Dark banner colour from the featured element. */
private fun Color.deep(k: Float) = Color(red * k, green * k, blue * k, 1f)

@Composable
private fun rememberSeason(): Pair<SeasonSpec, Long>? {
    val app = LocalApp.current
    val s = saveState() ?: return null
    val day = app.time.localDay()
    val spec = remember(day, s.installSalt) { SeasonLogic.current(s, day, app.balance) }
    return spec to day
}

// ---- S70 · Season hub ------------------------------------------------------------------------------

@Composable
fun SeasonScreen(nav: SeasonNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val (spec, day) = rememberSeason() ?: return
    var now by remember { mutableLongStateOf(app.time.now()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = app.time.now() } }
    val ec = spec.element.color()
    val tier = SeasonLogic.tier(s, b)
    val per = b.season.xpPerTier
    val missions = remember(s.season, day, s.campaign.next) { SeasonLogic.missions(s, day, b) }
    val week = SeasonLogic.weekKey(day, spec)
    val done = missions.count { SeasonLogic.claimed(s, it, week) || SeasonLogic.progress(s, it, week) >= it.goal }
    val mReady = missions.count { SeasonLogic.missionReady(s, it, week) }
    val pReady = SeasonLogic.readyCount(s, b)
    val days = seasonDays(app, spec).also { now }
    val board = remember(s.season.xp, (days * 24).toLong()) { SeasonLogic.board(s, spec, days, s.season.xp, b) }
    val me = board.first { it.me }
    Box(Modifier.fillMaxSize().background(ZunoColors.surfaceBase)) {
        DesignStage {
            ScreenHeader("Season", nav::back, "Back to Home", top = 10.dp)
            val banner = RoundedCornerShape(20.dp)
            Row(
                Modifier.padding(start = 24.dp, end = 24.dp, top = 62.dp).fillMaxWidth().height(124.dp).clip(banner)
                    .background(Brush.linearGradient(0f to ec.deep(0.45f), 0.55f to ec.deep(0.2f).copy(alpha = 0.9f).compositeOver(ZunoColors.surfaceRaised), 1f to ZunoColors.surfaceRaised))
                    .border(1.dp, ec.copy(alpha = 0.5f), banner).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                SeasonEmblem(ec, 96.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("SEASON ${spec.number}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 3.sp, color = spec.element.tint())
                    Text(spec.name.uppercase(), style = TextStyle(fontFamily = RussoOne, fontSize = 32.sp, lineHeight = 36.sp, color = ZunoColors.textPrimary), maxLines = 1)
                    Text("Featured element: ${spec.element.label} · ${spec.element.label} Shapes earn +${(b.season.featuredBonus * 100).toInt()}% Season XP", fontFamily = Rubik, fontSize = 13.sp, color = spec.element.tint(), maxLines = 1)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Ends in", fontFamily = Rubik, fontSize = 12.sp, color = spec.element.tint())
                    Text(span(secondsLeft(app, spec)), style = TextStyle(fontFamily = RussoOne, fontSize = 24.sp, color = ZunoColors.textPrimary))
                    Text("A new season starts right after", fontFamily = Rubik, fontSize = 11.sp, color = spec.element.tint())
                }
            }
            Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 198.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HubCard("SEASON PASS", ZunoColors.feedbackRewardSoft, Color(0x66FFC83D), pReady, nav::pass) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("Tier ${minOf(tier, b.season.passTiers)}", style = TextStyle(fontFamily = RussoOne, fontSize = 24.sp, color = ZunoColors.textPrimary))
                        Text(if (tier > b.season.passTiers) " + ${tier - b.season.passTiers} bonus" else " / ${b.season.passTiers} + ∞", Modifier.padding(bottom = 3.dp), fontFamily = Rubik, fontSize = 14.sp, color = ZunoColors.textSecondary)
                    }
                    Bar((s.season.xp % per).toFloat() / per, Color(0xFFFF8A4C), height = 8.dp)
                    Text("${Num.full(s.season.xp % per)} / ${Num.full(per)} XP to tier ${tier + 1}", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                    Box(Modifier.weight(1f))
                    Text(if (pReady > 0) "$pReady reward${if (pReady == 1) "" else "s"} ready to claim" else "Play any mode to earn Season XP", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.feedbackReward)
                }
                HubCard("MISSIONS", ZunoColors.brandMint, Color(0x595EEAD4), mReady, nav::missions) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("$done / ${missions.size}", style = TextStyle(fontFamily = RussoOne, fontSize = 24.sp, color = ZunoColors.textPrimary))
                        Text(" done", Modifier.padding(bottom = 3.dp), fontFamily = Rubik, fontSize = 14.sp, color = ZunoColors.textSecondary)
                    }
                    Text("Earn Season XP by playing your way. New missions every week.", fontFamily = Rubik, fontSize = 12.sp, lineHeight = 17.sp, color = ZunoColors.textSecondary)
                    Box(Modifier.weight(1f))
                    val refresh = app.time.secondsToMidnight() + (week + 6 - day) * 86_400
                    Text("${if (mReady > 0) "$mReady to claim · " else ""}refresh in ${span(refresh)}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.brandMint)
                }
                HubCard("SEASON RIVALS", ZunoColors.brandLilac, Color(0x66A78BFA), 0, nav::rivals) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("#${me.rank}", style = TextStyle(fontFamily = RussoOne, fontSize = 24.sp, color = ZunoColors.textPrimary))
                        Text(" of ${board.size}", Modifier.padding(bottom = 3.dp), fontFamily = Rubik, fontSize = 14.sp, color = ZunoColors.textSecondary)
                    }
                    Text(if (me.rank <= 10) "You are in the Top 10. Hold on to it until the season ends." else "Climb past ${me.rank - 10} more rival${if (me.rank - 10 == 1) "" else "s"} to reach the Top 10 rewards.",
                        fontFamily = Rubik, fontSize = 12.sp, lineHeight = 17.sp, color = ZunoColors.textSecondary)
                    Box(Modifier.weight(1f))
                    Text("${Num.full(s.season.xp)} season points", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.brandLilac)
                }
            }
        }
    }
}

@Composable
private fun RowScope.HubCard(tag: String, tagColor: Color, border: Color, badge: Int, onClick: () -> Unit, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(Modifier.weight(1f).height(150.dp)) {
        Column(
            Modifier.fillMaxSize().clip(shape).background(ZunoColors.surfaceRaised).border(1.dp, border, shape)
                .pressable(label = tag.lowercase().replaceFirstChar { it.uppercase() }, onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(tag, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 2.sp, color = tagColor)
            content()
        }
        if (badge > 0) Badge(badge, Modifier.align(Alignment.TopEnd).offset(4.dp, (-6).dp))
    }
}

// ---- S71 · Season pass -----------------------------------------------------------------------------

private val LEGEND_CHEST = IconSpec(listOf(IconPart(IconPaths.CHEST, Color(0xFFFFC83D), Color(0xFF7A4E00), 1f), IconPart(IconPaths.CHEST_LOCK, fill = Color(0xFF7A4E00))))
private val EPIC_CHEST = IconSpec(listOf(IconPart(IconPaths.CHEST, Color(0xFFA855F7), Color(0xFF3B0764), 1f), IconPart(IconPaths.CHEST_LOCK, fill = Color(0xFF3B0764))))

private fun iconFor(r: RewardSpec): IconSpec = when {
    r.legendaryChests > 0 -> LEGEND_CHEST
    r.chests > 0 || r.bonusChests > 0 -> EPIC_CHEST
    r.gems > 0 -> Currency.Gems.icon
    r.essence > 0 -> Currency.Essence.icon
    r.cores > 0 -> Currency.Cores.icon
    else -> Currency.Coins.icon
}

@Composable
fun SeasonPassScreen(nav: SeasonNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val (spec, _) = rememberSeason() ?: return
    val fx = LocalFeedback.current
    val scope = rememberCoroutineScope()
    val tier = SeasonLogic.tier(s, b)
    val per = b.season.xpPerTier
    val ready = SeasonLogic.readyTiers(s, b)
    val bonus = SeasonLogic.readyBonus(s, b)
    val first = (ready.firstOrNull() ?: (tier + 1)).coerceIn(1, b.season.passTiers) - 1
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (first - 1).coerceAtLeast(0))
    fun claim(f: (com.zunogen.shapelegends.game.save.SaveState) -> com.zunogen.shapelegends.game.save.SaveState) {
        fx.claim(); app.audio.play(com.zunogen.shapelegends.audio.Cue.Claim)
        scope.launch { app.store.update(f) }
    }
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(400f, 80f, 480f, 200f, spec.element.color().deep(0.3f)))) {
        DesignStage {
            ScreenHeader("Season pass", nav::back, "Back to season", top = 10.dp, overline = "${spec.name.uppercase()} · FREE FOR EVERYONE", overlineColor = spec.element.tint()) {
                if (ready.size + bonus > 0) ZButton("Claim all (${ready.size + bonus})", { claim { SeasonLogic.claimAllPass(it, b) } }, kind = ButtonKind.Reward, height = 40.dp, radius = 12.dp, fontSize = 13.sp, glow = false)
            }
            Row(
                Modifier.padding(start = 24.dp, end = 24.dp, top = 64.dp).fillMaxWidth().height(44.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xE6121933)).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Tier $tier", style = TextStyle(fontFamily = RussoOne, fontSize = 18.sp, color = ZunoColors.textPrimary))
                Bar((s.season.xp % per).toFloat() / per, Modifier.weight(1f), height = 10.dp, fill = Brush.horizontalGradient(listOf(spec.element.color(), ZunoColors.feedbackReward)))
                Text("${Num.full(s.season.xp % per)} / ${Num.full(per)} Season XP", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSoft)
                Text("+${(b.season.featuredBonus * 100).toInt()}% with ${spec.element.label}", fontFamily = Rubik, fontSize = 12.sp, color = spec.element.tint())
            }
            LazyRow(
                Modifier.padding(start = 24.dp, top = 118.dp).fillMaxWidth().height(230.dp), state = list,
                contentPadding = PaddingValues(end = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items((1..b.season.passTiers).toList(), key = { it }) { n ->
                    val pt = SeasonGenerator.passTier(n, b)
                    val claimed = n in s.season.claimed
                    val reached = n <= tier
                    val isReady = reached && !claimed
                    val shape = RoundedCornerShape(16.dp)
                    Column(
                        Modifier.width(if (pt.big) 120.dp else 96.dp).height(212.dp).graphicsLayer { alpha = if (claimed) 0.6f else 1f }.clip(shape)
                            .background(if (isReady) Brush.verticalGradient(listOf(Color(0xFF3A2A08), ZunoColors.surfaceRaised)) else if (pt.big) Brush.verticalGradient(listOf(Color(0xFF22143A), ZunoColors.surfaceRaised)) else Brush.verticalGradient(listOf(ZunoColors.surfaceRaised, ZunoColors.surfaceRaised)))
                            .border(2.dp, if (isReady) ZunoColors.feedbackReward else if (n == tier + 1) Color(0x99FF8A4C) else Color.White.copy(alpha = 0.08f), shape).padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("TIER $n", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (isReady) ZunoColors.feedbackRewardSoft else ZunoColors.textSecondary)
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { ZIcon(iconFor(pt.reward), if (pt.big) 52.dp else 38.dp) }
                        Text(pt.label, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.textPrimary, textAlign = TextAlign.Center, maxLines = 2)
                        Box(Modifier.fillMaxWidth().height(36.dp), contentAlignment = Alignment.Center) {
                            when {
                                isReady -> ZButton("Claim", { claim { SeasonLogic.claimTier(it, n, b) } }, Modifier.fillMaxWidth(), kind = ButtonKind.Reward, height = 36.dp, radius = 10.dp, fontSize = 12.sp, glow = false)
                                claimed -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    ZIcon(IconPaths.CHECK, 14.dp, stroke = ZunoColors.feedbackSuccessSoft, strokeWidth = 3f)
                                    Text("Claimed", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.feedbackSuccessSoft)
                                }
                                else -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    ZIcon(IconPaths.LOCK, 12.dp, stroke = ZunoColors.textLabel, strokeWidth = 2.6f)
                                    Text("Tier $n", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textLabel)
                                }
                            }
                        }
                    }
                }
                item {
                    val shape = RoundedCornerShape(16.dp)
                    Column(
                        Modifier.width(170.dp).height(212.dp).clip(shape).background(Brush.verticalGradient(listOf(Color(0xFF2E1A5A), ZunoColors.surfaceRaised)))
                            .border(2.dp, Color(0xFFA855F7), shape).padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                    ) {
                        Text("∞", style = TextStyle(fontFamily = RussoOne, fontSize = 36.sp, color = Color(0xFFD4A5FF)))
                        Text("Bonus tiers", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.textPrimary)
                        Text("After tier ${b.season.passTiers}, every ${Num.full(per)} XP gives another bonus chest, with no limit.", fontFamily = Rubik, fontSize = 12.sp, lineHeight = 17.sp, color = ZunoColors.textSoft, textAlign = TextAlign.Center)
                        if (bonus > 0) ZButton("Claim $bonus", { claim { SeasonLogic.claimBonus(it, b) } }, Modifier.fillMaxWidth(), kind = ButtonKind.Reward, height = 36.dp, radius = 10.dp, fontSize = 12.sp, glow = false)
                    }
                }
            }
        }
    }
}

// ---- S72 · Season missions -------------------------------------------------------------------------

@Composable
fun SeasonMissionsScreen(nav: SeasonNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val (spec, day) = rememberSeason() ?: return
    val fx = LocalFeedback.current
    val scope = rememberCoroutineScope()
    val week = SeasonLogic.weekKey(day, spec)
    val missions = remember(s.season, day, s.campaign.next) { SeasonLogic.missions(s, day, b) }
    val ready = missions.count { SeasonLogic.missionReady(s, it, week) }
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(400f, 100f, 420f, 200f, Color(0xFF0E3A44)))) {
        DesignStage {
            ScreenHeader("Season missions", nav::back, "Back to season", top = 10.dp, subtitle = "New missions in ${span(app.time.secondsToMidnight() + (week + 6 - day) * 86_400)}") {
                if (ready > 0) ZButton("Claim all ($ready)", {
                    fx.claim(); app.audio.play(com.zunogen.shapelegends.audio.Cue.Claim)
                    scope.launch { app.store.update { SeasonLogic.claimAllMissions(it, day, b) } }
                }, kind = ButtonKind.Reward, height = 40.dp, radius = 12.dp, fontSize = 13.sp, glow = false)
            }
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 64.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                missions.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { m ->
                            val p = SeasonLogic.progress(s, m, week).coerceAtMost(m.goal)
                            val done = SeasonLogic.claimed(s, m, week)
                            val isReady = SeasonLogic.missionReady(s, m, week)
                            val complete = p >= m.goal
                            val shape = RoundedCornerShape(14.dp)
                            Row(
                                Modifier.weight(1f).height(58.dp).graphicsLayer { alpha = if (done) 0.6f else 1f }.clip(shape)
                                    .background(if (isReady) Brush.horizontalGradient(listOf(Color(0xFF3A2A08), ZunoColors.surfaceRaised)) else Brush.horizontalGradient(listOf(ZunoColors.surfaceRaised, ZunoColors.surfaceRaised)))
                                    .border(1.dp, if (isReady) Color(0x99FFC83D) else Color.White.copy(alpha = 0.08f), shape).padding(start = 12.dp, end = 10.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(m.text, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        val c = if (complete) ZunoColors.feedbackSuccessSoft else ZunoColors.brandMint
                                        Bar(p.toFloat() / m.goal, Modifier.weight(1f), fill = Brush.horizontalGradient(listOf(c, c)), track = ZunoColors.surfaceBase)
                                        Text("${Num.full(p)} / ${Num.full(m.goal)}", fontFamily = Rubik, fontSize = 11.sp, color = ZunoColors.textSecondary)
                                    }
                                }
                                Text("+${m.xp} XP", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFFFFB48F), maxLines = 1)
                                Box(Modifier.width(72.dp), contentAlignment = Alignment.Center) {
                                    when {
                                        isReady -> ZButton("Claim", {
                                            fx.claim(); app.audio.play(com.zunogen.shapelegends.audio.Cue.Claim)
                                            scope.launch { app.store.update { SeasonLogic.claimMission(it, m, week, b) } }
                                        }, Modifier.fillMaxWidth(), kind = ButtonKind.Reward, height = 40.dp, radius = 10.dp, fontSize = 12.sp, glow = false)
                                        done -> ZIcon(IconPaths.CHECK, 18.dp, stroke = ZunoColors.feedbackSuccessSoft, strokeWidth = 3f)
                                        else -> Text("In progress", fontFamily = Rubik, fontSize = 11.sp, color = ZunoColors.textLabel)
                                    }
                                }
                            }
                        }
                        if (row.size == 1) Box(Modifier.weight(1f))
                    }
                }
            }
            Text("Missions count every mode. ${spec.element.label} Shapes add +${(b.season.featuredBonus * 100).toInt()}% Season XP this season.",
                Modifier.padding(start = 24.dp, top = 326.dp), fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
        }
    }
}

// ---- S73 · Season rivals ---------------------------------------------------------------------------

@Composable
fun SeasonRivalsScreen(nav: SeasonNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val (spec, _) = rememberSeason() ?: return
    val days = seasonDays(app, spec)
    val board = remember(s.season.xp, (days * 24).toLong()) { SeasonLogic.board(s, spec, days, s.season.xp, b, "${s.profile.name} (you)") }
    val me = board.first { it.me }
    // Rank at the start of today, from the XP you had then.
    val startRank = SeasonLogic.rank(s, spec, kotlin.math.floor(days), s.season.dayStartXp, b)
    val moved = startRank - me.rank
    val tenth = board.getOrNull(9)
    val avatar = s.shape(s.profile.avatarShapeId) ?: s.leader
    val genomes = remember(spec.index) { board.associate { it.avatarSeed to GenomeGenerator.generate(it.avatarSeed) } }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (me.rank - 4).coerceAtLeast(0))
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(400f, 180f, 380f, 220f, Color(0xFF22104A)))) {
        DesignStage {
            ScreenHeader("Season Rivals", nav::back, "Back to season", top = 10.dp, subtitle = "Rivals are simulated on your device. No internet needed.")
            val card = RoundedCornerShape(18.dp)
            Column(
                Modifier.offset(24.dp, 64.dp).width(190.dp).height(284.dp).clip(card).background(Color(0xEB121933)).border(1.dp, Color(0x73A78BFA), card).padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("YOUR RANK", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 2.sp, color = ZunoColors.brandLilac)
                Text("#${me.rank}", style = TextStyle(fontFamily = RussoOne, fontSize = 48.sp, lineHeight = 52.sp, color = ZunoColors.textPrimary))
                Text("of ${board.size} rivals", fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSecondary)
                Text("${Num.full(me.score)} pts", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ZunoColors.textPrimary)
                val pill = RoundedCornerShape(999.dp)
                Box(Modifier.height(24.dp).clip(pill).background(if (moved > 0) Color(0xFF14532D) else if (moved < 0) Color(0xFF4C1D1D) else ZunoColors.surfaceRaised2).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                    Text(if (moved > 0) "▲ $moved today" else if (moved < 0) "▼ ${-moved} today" else "— today", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                        color = if (moved > 0) ZunoColors.feedbackSuccessSoft else if (moved < 0) ZunoColors.feedbackDangerSoft else ZunoColors.textSoft)
                }
                Box(Modifier.weight(1f))
                Text(
                    if (me.rank <= 10 || tenth == null) "You are in the Top 10. Keep earning Season XP to stay there." else "${Num.full(tenth.score - me.score + 1)} pts to reach #10 and the Top 10 reward",
                    fontFamily = Rubik, fontSize = 12.sp, lineHeight = 17.sp, color = ZunoColors.textSoft, textAlign = TextAlign.Center,
                )
            }
            LazyColumn(Modifier.offset(228.dp, 64.dp).width(340.dp).height(284.dp), state = list, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(board, key = { it.rank }) { e ->
                    val shape = RoundedCornerShape(10.dp)
                    Row(
                        Modifier.padding(end = 6.dp).fillMaxWidth().height(38.dp).clip(shape).background(if (e.me) Color(0xFF2E2A7A) else ZunoColors.surfaceRaised)
                            .border(1.dp, if (e.me) Color(0xFF8B5CF6) else Color.White.copy(alpha = 0.06f), shape).padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("${e.rank}", Modifier.width(28.dp), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                            color = when { e.rank == 1 -> ZunoColors.feedbackReward; e.rank <= 5 -> ZunoColors.feedbackRewardSoft; e.rank <= 10 -> ZunoColors.brandLilac; else -> ZunoColors.textSecondary })
                        Box(Modifier.size(28.dp).clip(RoundedCornerShape(999.dp)).background(ZunoColors.surfaceRaised2), contentAlignment = Alignment.TopCenter) {
                            val g = if (e.me) avatar?.genome else genomes[e.avatarSeed]
                            g?.let { ShapeFighter(it, 34.dp, Modifier.requiredSize(34.dp, 37.4.dp), skin = if (e.me) avatar?.skin ?: 0 else 0, showShadow = false) }
                        }
                        Text(e.name, Modifier.weight(1f), fontFamily = Rubik, fontWeight = if (e.me) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp, color = ZunoColors.textPrimary, maxLines = 1)
                        Text(Num.full(e.score), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.textPrimary)
                    }
                }
            }
            Column(
                Modifier.align(Alignment.TopEnd).offset((-24).dp, 64.dp).width(194.dp).height(284.dp).clip(card).background(Color(0xEB121933))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), card).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SectionLabel("SEASON-END REWARDS", size = 11.sp)
                val mine = SeasonGenerator.END_TIERS.first { me.rank <= it.first }.first
                SeasonGenerator.END_TIERS.forEach { (limit, label) ->
                    val r = SeasonGenerator.endReward(if (limit == Int.MAX_VALUE) 1000 else limit)
                    val on = limit == mine
                    val shape = RoundedCornerShape(10.dp)
                    Row(
                        Modifier.fillMaxWidth().height(34.dp).clip(shape).background(if (limit == 1) Color(0xFF2A1F05) else if (on) Color(0xFF1E1A52) else ZunoColors.surfaceRaised)
                            .border(1.dp, if (on) Color(0xFF8B5CF6) else if (limit == 1) Color(0x80FFC83D) else Color.White.copy(alpha = 0.08f), shape).padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(label, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.textPrimary)
                        Text(SeasonLogic.rewardName(r), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (limit == 1) ZunoColors.feedbackReward else ZunoColors.brandMint)
                    }
                }
                Box(Modifier.weight(1f))
                Text("Rewards go to your Inbox when the season ends.", fontFamily = Rubik, fontSize = 11.sp, lineHeight = 15.sp, color = ZunoColors.textSecondary)
            }
        }
    }
}

// ---- S74 · Season end ------------------------------------------------------------------------------

@Composable
fun SeasonEndScreen(nav: SeasonNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val scope = rememberCoroutineScope()
    val sum = s.lastSeason ?: run { LaunchedEffect(Unit) { nav.newSeason() }; return }
    val ec = sum.element.color()
    fun leave(go: () -> Unit) { scope.launch { app.store.update { SeasonLogic.seenEnd(it) }; go() } }
    androidx.activity.compose.BackHandler { leave(nav::newSeason) }
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(0f to ec.deep(0.3f), 0.6f to ZunoColors.surfaceBase))) {
        DesignStage {
            Row(Modifier.offset(24.dp, 22.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                SeasonEmblem(ec, 64.dp)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("SEASON ${sum.index + 1} COMPLETE", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 3.sp, color = sum.element.tint())
                    Text(sum.name, style = TextStyle(fontFamily = RussoOne, fontSize = 30.sp, lineHeight = 34.sp, color = ZunoColors.textPrimary))
                }
            }
            val stats = listOf("Final rank" to "#${sum.rank} of ${sum.entries}", "Pass tier reached" to "${sum.tier}", "Battles won" to Num.full(sum.wins), "Best Tower floor" to if (sum.towerBest > 0) Num.full(sum.towerBest) else "—")
            Column(Modifier.offset(24.dp, 104.dp).width(420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                stats.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (k, v) ->
                            Column(Modifier.weight(1f).height(72.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xE6121933)).border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp)).padding(horizontal = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
                                Text(k, fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                                Text(v, style = TextStyle(fontFamily = RussoOne, fontSize = 24.sp, color = ZunoColors.textPrimary))
                            }
                        }
                    }
                }
            }
            val panel = RoundedCornerShape(18.dp)
            Column(
                Modifier.align(Alignment.TopEnd).offset((-24).dp, 22.dp).width(316.dp).height(262.dp).clip(panel).background(Color(0xEB121933)).border(1.dp, Color(0x66FFC83D), panel).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SectionLabel("SENT TO YOUR INBOX", color = ZunoColors.feedbackRewardSoft)
                sum.lines.forEach { l ->
                    Row(Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(10.dp)).background(ZunoColors.surfaceSunken).padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        when (l.kind) {
                            "badge" -> ZIcon(IconPaths.FLAME, 22.dp, fill = Color(0xFFFF8A4C))
                            "pass" -> ZIcon(EPIC_CHEST, 22.dp)
                            else -> ZIcon(if (l.label.contains("chest")) LEGEND_CHEST else Currency.Gems.icon, 22.dp)
                        }
                        Text(l.label, Modifier.weight(1f), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(l.why, fontFamily = Rubik, fontSize = 11.sp, color = ZunoColors.textSecondary, maxLines = 1)
                    }
                }
                Box(Modifier.weight(1f))
                Text("Arena ratings above ${Num.full(b.arena.startRating.toLong())} ease halfway back so everyone starts fresh. Your Shapes, levels and stars stay.",
                    fontFamily = Rubik, fontSize = 12.sp, lineHeight = 17.sp, color = ZunoColors.textSoft)
            }
            ZButton("Open Inbox", { leave(nav::inbox) }, Modifier.offset(24.dp, 298.dp).width(180.dp), kind = ButtonKind.Secondary, height = 48.dp, fontSize = 14.sp)
            ZButton("SEE SEASON ${sum.index + 2}", { leave(nav::newSeason) }, Modifier.align(Alignment.TopEnd).offset((-24).dp, 298.dp).width(316.dp), height = 48.dp, fontSize = 18.sp, display = true, glow = false)
        }
    }
}

// ---- S75 · New season ------------------------------------------------------------------------------

@Composable
fun NewSeasonScreen(nav: SeasonNav) {
    val app = LocalApp.current
    saveState() ?: return
    val b = app.balance
    val (spec, _) = rememberSeason() ?: return
    val scope = rememberCoroutineScope()
    val ec = spec.element.color()
    fun go() { scope.launch { app.store.update { SeasonLogic.seenIntro(it) }; nav.home() } }
    androidx.activity.compose.BackHandler { go() }
    LaunchedEffect(Unit) { app.audio.play(com.zunogen.shapelegends.audio.Cue.LevelUp) }
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceNight, Glow(560f, 170f, 360f, 260f, ec.deep(0.75f)))) {
        DesignStage {
            Box(Modifier.align(Alignment.TopEnd).offset((-90).dp, 70.dp)) { SeasonEmblem(ec, 200.dp) }
            Column(Modifier.offset(40.dp, 60.dp).width(420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("A NEW SEASON BEGINS", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 4.sp, color = spec.element.tint())
                Text("SEASON ${spec.number}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = spec.element.tint())
                Text(spec.name.uppercase(), style = TextStyle(fontFamily = RussoOne, fontSize = 48.sp, lineHeight = 52.sp, color = ZunoColors.textPrimary, shadow = androidx.compose.ui.graphics.Shadow(ec.deep(0.35f), androidx.compose.ui.geometry.Offset(0f, 8f), 0f)), maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.zunogen.shapelegends.ui.components.Tag(spec.element.label, ec, height = 26.dp)
                    Text("${spec.element.label} Shapes earn +${(b.season.featuredBonus * 100).toInt()}% Season XP", fontFamily = Rubik, fontSize = 14.sp, color = ZunoColors.textPrimary)
                }
                Text("${b.season.lengthDays} days · a fresh ${b.season.passTiers}-tier pass with unlimited bonus tiers, new weekly missions and ${b.season.rivals} new rivals.",
                    fontFamily = Rubik, fontSize = 13.sp, lineHeight = 19.sp, color = ZunoColors.textSoft)
                val cta = RoundedCornerShape(14.dp)
                Box(Modifier.padding(top = 8.dp).width(220.dp).height(48.dp).clip(cta).background(Brush.verticalGradient(listOf(ec, ec.deep(0.75f)))).pressable(label = "Let's go") { go() }, contentAlignment = Alignment.Center) {
                    Text("LET'S GO", style = TextStyle(fontFamily = RussoOne, fontSize = 18.sp, letterSpacing = 2.sp, color = Color.White))
                }
            }
        }
    }
}
