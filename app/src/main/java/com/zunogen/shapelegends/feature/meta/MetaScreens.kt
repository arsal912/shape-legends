package com.zunogen.shapelegends.feature.meta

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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.LocalApp
import com.zunogen.shapelegends.audio.Cue
import com.zunogen.shapelegends.feature.common.DesignStage
import com.zunogen.shapelegends.feature.common.items
import com.zunogen.shapelegends.feature.common.saveState
import com.zunogen.shapelegends.feature.shapes.applyOp
import com.zunogen.shapelegends.game.balance.RewardSpec
import com.zunogen.shapelegends.game.save.Achievements
import com.zunogen.shapelegends.game.save.DailyLogin
import com.zunogen.shapelegends.game.save.Inbox
import com.zunogen.shapelegends.game.save.Items
import com.zunogen.shapelegends.game.save.Quests
import com.zunogen.shapelegends.game.save.Reason
import com.zunogen.shapelegends.game.save.Shop
import com.zunogen.shapelegends.game.util.Num
import com.zunogen.shapelegends.game.util.localDay
import com.zunogen.shapelegends.game.util.dayOf
import com.zunogen.shapelegends.game.util.secondsToMidnight
import com.zunogen.shapelegends.game.util.secondsToWeekReset
import com.zunogen.shapelegends.game.util.weekKey
import com.zunogen.shapelegends.ui.components.ButtonKind
import com.zunogen.shapelegends.ui.components.Currency
import com.zunogen.shapelegends.ui.components.CurrencyIcon
import com.zunogen.shapelegends.ui.components.CurrencyPill
import com.zunogen.shapelegends.ui.components.Glow
import com.zunogen.shapelegends.ui.components.IconPart
import com.zunogen.shapelegends.ui.components.IconPaths
import com.zunogen.shapelegends.ui.components.IconSpec
import com.zunogen.shapelegends.ui.components.IconSquare
import com.zunogen.shapelegends.ui.components.LocalFeedback
import com.zunogen.shapelegends.ui.components.LocalToaster
import com.zunogen.shapelegends.ui.components.ScreenHeader
import com.zunogen.shapelegends.ui.components.SectionLabel
import com.zunogen.shapelegends.ui.components.ZButton
import com.zunogen.shapelegends.ui.components.ZIcon
import com.zunogen.shapelegends.ui.components.pressable
import com.zunogen.shapelegends.ui.components.screenBackground
import com.zunogen.shapelegends.ui.fighter.ShapeFighter
import com.zunogen.shapelegends.ui.theme.LocalReduceMotion
import com.zunogen.shapelegends.ui.theme.RussoOne
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoColors
import com.zunogen.shapelegends.ui.theme.frame
import com.zunogen.shapelegends.ui.theme.text
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Where meta screens send the player (quest "Go" buttons, currency sources…). */
interface MetaNav {
    fun back(); fun home(); fun link(key: String); fun chest(kind: String); fun shape(id: Long); fun purchase(currency: String); fun inventory(); fun shop()
}

private val CHEST_EPIC = IconSpec(listOf(IconPart("M2 10 H22 V21 H2 Z M2 10 L4 4 H20 L22 10", Color(0xFFA855F7), Color(0xFF3B0764), 1.5f), IconPart("M10 10 H14 V15 H10 Z", fill = Color(0xFF3B0764))))
private val CHEST_GOLD = IconSpec(listOf(IconPart(IconPaths.CHEST, Color(0xFFFFC83D), Color(0xFF7A4E00), 1f), IconPart(IconPaths.CHEST_LOCK, fill = Color(0xFF7A4E00))))
private val CHEST_BONUS = IconSpec(listOf(IconPart(IconPaths.CHEST, Color(0xFF5EEAD4), Color(0xFF0F766E), 1f), IconPart(IconPaths.CHEST_LOCK, fill = Color(0xFF0F766E))))

private fun rewardIcon(r: RewardSpec): IconSpec = r.items().firstOrNull()?.first?.icon ?: CHEST_EPIC
private fun rewardLabel(r: RewardSpec): String = if (r.chests > 0 && r.coins == 0L && r.gems == 0L) "Epic chest" else r.items().firstOrNull()?.let { (c, n) -> if (c == Currency.Chest) "Epic chest" else Num.full(n) } ?: ""

/** S13 · Daily rewards: a 7-day calendar for the current week. */
@Composable
fun DailyLoginScreen(nav: MetaNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val fx = LocalFeedback.current
    val toast = LocalToaster.current
    val scope = rememberCoroutineScope()
    val day = app.time.localDay(); val week = DailyLogin.cycleStart(day, app.time.dayOf(s.createdAt))
    val states = DailyLogin.states(s, day, week)
    val today = (day - week).toInt()
    val can = DailyLogin.available(s, day, week)
    val pulse = if (LocalReduceMotion.current) 0f else rememberInfiniteTransition(label = "today").animateFloat(0f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Restart), label = "p").value
    Box(Modifier.fillMaxSize().background(ZunoColors.surfaceNight)) {
        DesignStage {
            val shape = RoundedCornerShape(22.dp)
            Column(Modifier.align(Alignment.TopCenter).padding(top = 20.dp).width(720.dp).height(320.dp).clip(shape)
                .background(Brush.verticalGradient(listOf(Color(0xFF1E1A52), ZunoColors.surfaceRaised))).border(1.dp, Color(0x59FFC83D), shape).padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Daily rewards", style = TextStyle(fontFamily = RussoOne, fontSize = 24.sp, color = ZunoColors.feedbackReward))
                    Text("Day ${today + 1} of 7 · streak ${s.login.streak}", fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSecondary)
                    Box(Modifier.weight(1f))
                    IconSquare(IconPaths.CLOSE, "Close", nav::back, radius = 12.dp, background = ZunoColors.surfaceSunken, iconSize = 18.dp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    states.forEachIndexed { i, st ->
                        val r = DailyLogin.reward(i, s.login.totalDays / 7, b)
                        val big = i == 6
                        val isToday = st == DailyLogin.DayState.Today
                        val bd = if (isToday) ZunoColors.feedbackReward else if (big) Color(0xFFA855F7) else Color.White.copy(alpha = 0.08f)
                        val cell = RoundedCornerShape(16.dp)
                        Box(Modifier.weight(if (big) 1.6f else 1f).height(150.dp)) {
                            Column(
                                Modifier.fillMaxSize().graphicsLayer { alpha = when (st) { DailyLogin.DayState.Missed -> 0.5f; DailyLogin.DayState.Claimed -> 0.75f; else -> 1f } }
                                    .let { if (isToday) it.border((2 + 8 * pulse).dp, ZunoColors.feedbackReward.copy(alpha = 0.6f * (1 - pulse)), cell) else it }
                                    .clip(cell)
                                    .background(if (isToday) Brush.verticalGradient(listOf(Color(0xFF3A2A08), ZunoColors.surfaceRaised2)) else if (big) Brush.verticalGradient(listOf(Color(0xFF2E1A4A), ZunoColors.surfaceRaised)) else Brush.verticalGradient(listOf(ZunoColors.surfaceSunken, ZunoColors.surfaceSunken)))
                                    .border(2.dp, bd, cell).padding(horizontal = 6.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                            ) {
                                Text("DAY ${i + 1}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp, color = if (isToday) ZunoColors.feedbackRewardSoft else ZunoColors.textSoft)
                                ZIcon(if (r.chests > 0) CHEST_EPIC else rewardIcon(r), if (big) 56.dp else 40.dp)
                                Text(rewardLabel(r), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ZunoColors.textPrimary)
                                Text(when (st) { DailyLogin.DayState.Claimed -> "Claimed"; DailyLogin.DayState.Missed -> "Missed"; DailyLogin.DayState.Today -> "Today"; else -> if (big) "Big reward" else "Soon" },
                                    fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp,
                                    color = when (st) { DailyLogin.DayState.Claimed -> ZunoColors.feedbackSuccessSoft; DailyLogin.DayState.Missed -> ZunoColors.textLabel; DailyLogin.DayState.Today -> ZunoColors.feedbackReward; else -> ZunoColors.textSecondary })
                            }
                            if (st == DailyLogin.DayState.Claimed) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp).clip(RoundedCornerShape(999.dp)).background(ZunoColors.feedbackSuccess), contentAlignment = Alignment.Center) {
                                ZIcon(IconPaths.CHECK, 12.dp, stroke = Color(0xFF052E16), strokeWidth = 3f)
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Come back every day. Day 7 is an Epic chest, then the calendar starts again.", Modifier.weight(1f), fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                    if (can) ZButton("CLAIM DAY ${today + 1}", {
                        if (!app.clockOk()) { fx.error(); toast.show(com.zunogen.shapelegends.AppContainer.CLOCK_MESSAGE) }
                        else { fx.claim(); scope.launch { app.store.claim("login:$day") { DailyLogin.claim(it, day, week, b) } } }
                    }, Modifier.width(220.dp), kind = ButtonKind.Reward, height = 48.dp, fontSize = 18.sp, display = true, glow = false)
                    else ZButton("Done · see you tomorrow", nav::back, Modifier.width(220.dp), height = 48.dp, fontSize = 14.sp, glow = false)
                }
            }
        }
    }
}

/** S14 · Inbox: gifts and notes, claim one or all. */
@Composable
fun InboxScreen(nav: MetaNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val fx = LocalFeedback.current
    val scope = rememberCoroutineScope()
    val left = Inbox.unread(s)
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(400f, 120f, 420f, 200f, Color(0xFF1A1F48)))) {
        DesignStage {
            ScreenHeader("Inbox", nav::back, "Back to Home", top = 10.dp, subtitle = if (left > 0) "$left new" else "All caught up") {
                if (left > 0) ZButton("Claim all", { fx.claim(); scope.launch { app.store.update { Inbox.claimAll(it, b) } } }, kind = ButtonKind.Reward, height = 40.dp, radius = 12.dp, fontSize = 14.sp, glow = false)
            }
            if (s.inbox.isEmpty()) {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ZIcon(IconPaths.MAIL, 48.dp, stroke = ZunoColors.textLabel)
                    Text("No messages yet. Gifts for milestones and seasons arrive here.", fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSecondary)
                }
            } else LazyColumn(Modifier.padding(start = 24.dp, end = 24.dp, top = 64.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
                items(s.inbox, key = { it.id }) { m ->
                    val r = RoundedCornerShape(14.dp)
                    val has = m.reward != RewardSpec()
                    Row(Modifier.fillMaxWidth().height(66.dp).graphicsLayer { alpha = if (m.claimed) 0.6f else 1f }.clip(r).background(if (m.claimed) ZunoColors.surfaceSunken else ZunoColors.surfaceRaised)
                        .border(1.dp, Color.White.copy(alpha = if (m.claimed) 0.04f else 0.1f), r).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val icon = when (m.kind) { "level" -> IconPaths.STAR; "chapter" -> IconPaths.FLAG; "season" -> IconPaths.FLAME; "tip" -> IconPaths.INFO; else -> IconPaths.GIFT }
                        val ic = when (m.kind) { "level" -> Color(0xFFA78BFA); "chapter" -> ZunoColors.brandMint; "season" -> Color(0xFFFF8A4C); "tip" -> ZunoColors.textLink; else -> ZunoColors.feedbackReward }
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(ZunoColors.surfaceSunken), contentAlignment = Alignment.Center) { ZIcon(icon, 22.dp, stroke = ic, strokeWidth = 2f) }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(m.title, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ZunoColors.textPrimary, maxLines = 1)
                            Text(m.body, fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        m.reward.items().take(3).forEach { (c, n) ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                CurrencyIcon(c, 18.dp)
                                Text(if (c == Currency.Chest) "Epic chest" else Num.compact(n), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.textPrimary)
                            }
                        }
                        when {
                            m.claimed -> Text(if (has) "Claimed" else "Read", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = ZunoColors.textLabel)
                            has -> ZButton("Claim", { fx.claim(); scope.launch { app.store.claim("inbox:${m.id}") { Inbox.claim(it, m.id, b) } } }, Modifier.width(84.dp), kind = ButtonKind.Reward, height = 40.dp, radius = 10.dp, fontSize = 13.sp, glow = false)
                            else -> ZButton("Got it", { scope.launch { app.store.update { Inbox.claim(it, m.id, b) } } }, Modifier.width(84.dp), kind = ButtonKind.Secondary, height = 40.dp, radius = 10.dp, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

/** S80 · Quests: daily and weekly lists, activity-point chests. */
@Composable
fun QuestsScreen(nav: MetaNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val fx = LocalFeedback.current
    val toast = LocalToaster.current
    val scope = rememberCoroutineScope()
    val day = app.time.localDay(); val week = app.time.weekKey()
    var weekly by rememberSaveable { mutableStateOf(false) }
    val list = if (weekly) Quests.weekly(s, week, b) else Quests.daily(s, day, b)
    val ready = list.filter { q -> !Quests.claimed(s, Quests.claimKey(q, weekly, day, week)) && Quests.progress(s, q, weekly, day, week) >= q.goal }
    val points = Quests.points(s, day, b)
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(400f, 100f, 420f, 200f, Color(0xFF1E1A52)))) {
        DesignStage {
            ScreenHeader("Quests", nav::back, "Back to Home", top = 10.dp) {
                Row(Modifier.clip(RoundedCornerShape(12.dp)).background(ZunoColors.surfaceBase).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(false to "Daily", true to "Weekly").forEach { (w, label) ->
                        val on = weekly == w
                        Box(Modifier.height(34.dp).clip(RoundedCornerShape(10.dp)).background(if (on) ZunoColors.brandIndigo else Color.Transparent).pressable(role = Role.Tab) { weekly = w }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                            Text(label, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = if (on) Color.White else ZunoColors.textSoft)
                        }
                    }
                }
                Text("Resets in ${Num.timer(if (weekly) app.time.secondsToWeekReset() else app.time.secondsToMidnight())}", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                Box(Modifier.weight(1f))
                if (ready.isNotEmpty()) ZButton("Claim all (${ready.size})", {
                    fx.claim()
                    scope.launch { ready.forEach { q -> app.store.claim("quest:${Quests.claimKey(q, weekly, day, week)}") { Quests.claim(it, q, weekly, day, week, b) } } }
                }, kind = ButtonKind.Reward, height = 40.dp, radius = 12.dp, fontSize = 13.sp, glow = false)
            }
            // Activity points track.
            Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 62.dp).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xE6121933)).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column { Text("ACTIVITY", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 2.sp, color = ZunoColors.textLabel); Text("$points / 100", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ZunoColors.textPrimary) }
                BoxWithConstraints(Modifier.weight(1f).height(40.dp)) {
                    val w = maxWidth
                    com.zunogen.shapelegends.ui.components.Bar(points / 100f, ZunoColors.feedbackReward, Modifier.align(Alignment.CenterStart).fillMaxWidth(), height = 8.dp)
                    Quests.CHESTS.forEach { n ->
                        val key = "d:$day:chest:$n"
                        val open = key in s.quests.claimed
                        val can = points >= n && !open
                        val r = RoundedCornerShape(12.dp)
                        Box(Modifier.offset(x = w * (n * 0.94f / 100f) - 20.dp).size(40.dp).graphicsLayer { alpha = if (open) 0.6f else 1f }.clip(r).background(ZunoColors.surfaceRaised2)
                            .border(2.dp, if (can) ZunoColors.feedbackReward else if (open) Color(0x994ADE80) else Color.White.copy(alpha = 0.14f), r)
                            .pressable(label = "$n point chest, " + if (open) "opened" else if (can) "ready to open" else "${n - points} points to go") {
                                when {
                                    can -> { fx.claim(); scope.launch { app.store.claim("questchest:$day:$n") { Quests.claimChest(it, n, day, b) } }; toast.show("Chest opened: +${Num.full(Quests.CHEST_REWARD.coins)} Coins and ${Quests.CHEST_REWARD.gems} Gems.") }
                                    open -> toast.show("Already opened.")
                                    else -> toast.show("Earn ${n - points} more activity points to open it.")
                                }
                            }, contentAlignment = Alignment.Center) {
                            ZIcon(if (can) CHEST_GOLD else IconSpec(listOf(IconPart(IconPaths.CHEST, fill = if (open) ZunoColors.textDisabled else ZunoColors.textLabel))), 22.dp)
                        }
                    }
                }
            }
            LazyVerticalGrid(GridCells.Fixed(2), Modifier.padding(start = 24.dp, end = 24.dp, top = 124.dp).fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 10.dp)) {
                items(list, key = { it.id }) { q ->
                    val key = Quests.claimKey(q, weekly, day, week)
                    val prog = Quests.progress(s, q, weekly, day, week).coerceAtMost(q.goal)
                    val done = Quests.claimed(s, key)
                    val complete = prog >= q.goal
                    val isReady = complete && !done
                    val r = RoundedCornerShape(14.dp)
                    Row(Modifier.fillMaxWidth().height(66.dp).graphicsLayer { alpha = if (done) 0.6f else 1f }.clip(r)
                        .background(if (isReady) Brush.horizontalGradient(listOf(Color(0xFF3A2A08), ZunoColors.surfaceRaised)) else Brush.horizontalGradient(listOf(ZunoColors.surfaceRaised, ZunoColors.surfaceRaised)))
                        .border(1.dp, if (isReady) Color(0x99FFC83D) else Color.White.copy(alpha = 0.08f), r).padding(start = 12.dp, end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(q.text, Modifier.weight(1f), fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ZunoColors.textPrimary, maxLines = 1)
                                Text("+${q.points} pts", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFFA78BFA))
                                CurrencyIcon(Currency.Coins, 14.dp); Text(Num.compact(q.coins), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.feedbackRewardSoft)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                com.zunogen.shapelegends.ui.components.Bar(prog / q.goal.toFloat(), if (complete) ZunoColors.feedbackSuccessSoft else Color(0xFFA78BFA), Modifier.weight(1f))
                                Text("$prog / ${q.goal}", fontFamily = Rubik, fontSize = 11.sp, color = ZunoColors.textSecondary)
                            }
                        }
                        when {
                            isReady -> ZButton("Claim", { fx.claim(); scope.launch { app.store.claim("quest:$key") { Quests.claim(it, q, weekly, day, week, b) } } }, Modifier.width(70.dp), kind = ButtonKind.Reward, height = 40.dp, radius = 10.dp, fontSize = 13.sp, glow = false)
                            done -> Box(Modifier.width(70.dp), contentAlignment = Alignment.Center) { ZIcon(IconPaths.CHECK, 22.dp, stroke = ZunoColors.feedbackSuccessSoft, strokeWidth = 3f) }
                            else -> ZButton("Go", { nav.link(q.link) }, Modifier.width(70.dp), kind = ButtonKind.Secondary, height = 40.dp, radius = 10.dp, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

/** S81 · Achievements: four categories, infinite tiers, Gems per tier. */
@Composable
fun AchievementsScreen(nav: MetaNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val fx = LocalFeedback.current
    val scope = rememberCoroutineScope()
    var cat by rememberSaveable { mutableIntStateOf(0) }
    val colors = listOf(Color(0xFFFF8A4C), Color(0xFFC4B5FD), ZunoColors.brandMint, ZunoColors.feedbackReward)
    val icons = listOf(IconPaths.SWORD, IconPaths.GRID, IconPaths.FLAG, IconPaths.STAR)
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(400f, 120f, 420f, 200f, Color(0xFF1E1A52)))) {
        DesignStage {
            ScreenHeader("Achievements", nav::back, "Back", top = 10.dp) {
                val ready = Achievements.readyCount(s, b)
                if (ready > 0) Text("$ready ready to claim", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ZunoColors.feedbackRewardSoft)
            }
            Column(Modifier.offset(24.dp, 64.dp).width(180.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Achievements.CATEGORIES.forEachIndexed { i, label ->
                    val on = i == cat
                    val cnt = Achievements.ALL.count { it.category == i && Achievements.ready(s, it, b) }
                    Row(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(14.dp)).background(if (on) ZunoColors.surfaceRaised2 else ZunoColors.surfaceRaised)
                        .border(2.dp, if (on) colors[i] else Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp)).pressable(role = Role.Tab) { cat = i }.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ZIcon(icons[i], 22.dp, stroke = colors[i], strokeWidth = 2f)
                        Text(label, Modifier.weight(1f), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ZunoColors.textPrimary)
                        com.zunogen.shapelegends.ui.components.Badge(cnt)
                    }
                }
            }
            Column(Modifier.align(Alignment.TopEnd).offset((-24).dp, 64.dp).width(556.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Achievements.ALL.filter { it.category == cat }.forEach { a ->
                    val v = a.value(s, b)
                    val claimedTier = Achievements.claimedTier(s, a)
                    val ready = Achievements.ready(s, a, b)
                    val target = Achievements.threshold(if (ready) claimedTier else Achievements.reached(v))
                    val tierShown = if (ready) claimedTier + 1 else Achievements.reached(v) + 1
                    val medal = when { tierShown > 6 -> Color(0xFFFF9BE0); tierShown > 4 -> ZunoColors.feedbackReward; tierShown > 2 -> Color(0xFFCBD5E1); else -> Color(0xFFD6A36B) }
                    val r = RoundedCornerShape(14.dp)
                    Row(Modifier.fillMaxWidth().height(62.dp).clip(r)
                        .background(if (ready) Brush.horizontalGradient(listOf(Color(0xFF3A2A08), ZunoColors.surfaceRaised)) else Brush.horizontalGradient(listOf(ZunoColors.surfaceRaised, ZunoColors.surfaceRaised)))
                        .border(1.dp, if (ready) Color(0x99FFC83D) else Color.White.copy(alpha = 0.08f), r).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(999.dp)).background(medal).border(2.dp, ZunoColors.feedbackRewardInk, RoundedCornerShape(999.dp)), contentAlignment = Alignment.Center) {
                            Text("$tierShown", fontFamily = RussoOne, fontSize = 16.sp, color = ZunoColors.feedbackRewardInk)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(a.name, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ZunoColors.textPrimary)
                                Text("Tier $tierShown · ${a.desc}", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                com.zunogen.shapelegends.ui.components.Bar((v.toDouble() / target).toFloat(), if (ready) ZunoColors.feedbackSuccessSoft else ZunoColors.feedbackReward, Modifier.weight(1f))
                                Text("${Num.compact(v.coerceAtMost(target))} / ${Num.compact(target)}", fontFamily = Rubik, fontSize = 11.sp, color = ZunoColors.textSecondary)
                            }
                        }
                        if (ready) ZButton("+${Achievements.gems(claimedTier)}", { fx.claim(); scope.launch { app.store.claim("ach:${a.id}:$claimedTier") { Achievements.claim(it, a, b) } } },
                            Modifier.width(80.dp), kind = ButtonKind.Reward, height = 40.dp, radius = 10.dp, fontSize = 13.sp, glow = false, leading = { CurrencyIcon(Currency.Gems, 14.dp) })
                        else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) { CurrencyIcon(Currency.Gems, 14.dp); Text("${Achievements.gems(claimedTier)}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.textSecondary) }
                    }
                }
            }
        }
    }
}

/** S82 · Shop: free chest, daily deals, exchanges. Earned currency only. */
@Composable
fun ShopScreen(nav: MetaNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val fx = LocalFeedback.current
    val toast = LocalToaster.current
    val scope = rememberCoroutineScope()
    val day = app.time.localDay()
    var now by remember { mutableLongStateOf(app.time.now()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = app.time.now() } }
    val deals = remember(day, s.installSalt, s.profile.level) { Shop.deals(s, day) }
    val sold = Shop.sold(s, day)
    val freeReady = Shop.freeChestReady(s, now)
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(400f, 160f, 420f, 220f, Color(0xFF1E1A52)))) {
        DesignStage {
            ScreenHeader("Shop", nav::back, "Back to Home", top = 10.dp, subtitle = "Earned currency only · no real money") {
                com.zunogen.shapelegends.feature.shapes.HeaderLink("Inventory", nav::inventory)
                Box(Modifier.weight(1f))
                CurrencyPill(Currency.Coins, s.wallet.coins); CurrencyPill(Currency.Gems, s.wallet.gems)
            }
            val fc = RoundedCornerShape(18.dp)
            Column(Modifier.offset(24.dp, 64.dp).width(180.dp).height(284.dp).clip(fc).background(Brush.verticalGradient(0f to Color(0xFF3A2A08), 0.7f to ZunoColors.surfaceRaised))
                .border(2.dp, if (freeReady) ZunoColors.feedbackReward else Color.White.copy(alpha = 0.14f), fc)
                .pressable(label = if (freeReady) "Free chest, ready to open" else "Free chest, opens in ${Num.timer((s.shop.freeChestAt - now) / 1000)}") {
                    if (freeReady && !app.clockOk()) toast.show(com.zunogen.shapelegends.AppContainer.CLOCK_MESSAGE)
                    else if (freeReady) scope.launch { app.store.update { Shop.takeFreeChest(it, app.time.now(), b) ?: it }; nav.chest("free") }
                    else toast.show("A new free chest every ${b.economy.freeChestHours} hours.")
                }.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("FREE CHEST", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 2.sp, color = ZunoColors.feedbackRewardSoft)
                ZIcon(CHEST_GOLD, 110.dp)
                Text("A new one every ${b.economy.freeChestHours} hours.", fontFamily = Rubik, fontSize = 13.sp, lineHeight = 18.sp, color = ZunoColors.textSoft, textAlign = TextAlign.Center)
                Box(Modifier.weight(1f))
                Box(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(12.dp)).background(if (freeReady) com.zunogen.shapelegends.ui.theme.ZunoBrush.reward else Brush.linearGradient(listOf(ZunoColors.disabledFill, ZunoColors.disabledFill))), contentAlignment = Alignment.Center) {
                    Text(if (freeReady) "Open now" else Num.timer((s.shop.freeChestAt - now) / 1000), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = if (freeReady) ZunoColors.feedbackRewardInk else ZunoColors.textOnDisabled)
                }
            }
            Column(Modifier.align(Alignment.TopEnd).offset((-24).dp, 64.dp).width(558.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row { SectionLabel("DAILY DEALS", Modifier.weight(1f)); Text("New deals in ${Num.timer(app.time.secondsToMidnight())}", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    deals.forEach { d ->
                        val isSold = d.index in sold
                        val r = RoundedCornerShape(14.dp)
                        Column(Modifier.weight(1f).height(136.dp).graphicsLayer { alpha = if (isSold) 0.55f else 1f }.clip(r).background(ZunoColors.surfaceRaised).border(1.dp, Color.White.copy(alpha = 0.1f), r).padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ZIcon(dealIcon(d), 44.dp)
                            Text(d.label, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ZunoColors.textPrimary, maxLines = 1)
                            Text(d.save, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = ZunoColors.feedbackSuccessSoft)
                            Box(Modifier.weight(1f))
                            if (isSold) Box(Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(10.dp)).background(ZunoColors.surfaceBase), contentAlignment = Alignment.Center) {
                                Text("Sold out", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.textLabel)
                            } else Row(Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF0E2A33)).border(1.dp, Color(0x805EEAD4), RoundedCornerShape(10.dp))
                                .pressable(label = "Buy ${d.label} for ${d.price} Gems") {
                                    scope.launch {
                                        when (applyOp(app) { Shop.buyDeal(it, d, day, b) }) {
                                            null -> { fx.claim(); app.audio.play(Cue.Purchase); toast.show("Bought ${d.label}.") }
                                            Reason.NotEnoughGems -> nav.purchase("Gems")
                                            else -> Unit
                                        }
                                    }
                                }, horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                                CurrencyIcon(Currency.Gems, 14.dp); Text("${d.price}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.textPrimary)
                            }
                        }
                    }
                }
                SectionLabel("EXCHANGE & UPGRADES", Modifier.padding(top = 4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(Shop.Exchange.Coins, Shop.Exchange.Cores, Shop.Exchange.Slots).forEach { e ->
                        val price = Shop.exchangePrice(e, b)
                        val short = s.wallet.gems < price
                        val r = RoundedCornerShape(14.dp)
                        Column(Modifier.weight(1f).height(66.dp).clip(r).background(ZunoColors.surfaceRaised).border(1.dp, if (short) Color(0x80EF4444) else Color.White.copy(alpha = 0.1f), r)
                            .pressable(label = "${e.label} ${e.sub}") { nav.purchase(e.name) }.padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
                            Text(e.label, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.textPrimary)
                            Text(if (short) "${e.sub.removePrefix("for ")} · need more" else e.sub, fontFamily = Rubik, fontSize = 12.sp, color = if (short) ZunoColors.feedbackDangerText else ZunoColors.brandMint)
                        }
                    }
                }
            }
        }
    }
}

private fun dealIcon(d: com.zunogen.shapelegends.game.save.Deal): IconSpec = when (d.item) {
    "sweep" -> IconSpec(listOf(IconPart(IconPaths.BOLT, Color(0xFFFFC83D), Color(0xFF7A4E00), 1.4f)))
    "boost" -> IconSpec(listOf(IconPart("M12 19 V5 M6 11 L12 5 L18 11", stroke = Color(0xFF22C55E), strokeWidth = 3f)))
    "doubleCoins" -> Currency.Coins.icon
    else -> rewardIcon(d.reward)
}

/** S83 · Chest open: tap to open, rewards fly in. */
@Composable
fun ChestOpenScreen(kindKey: String, nav: MetaNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val fx = LocalFeedback.current
    val scope = rememberCoroutineScope()
    val kind = Items.ChestKind.entries.firstOrNull { it.key.endsWith(kindKey) } ?: Items.ChestKind.Free
    var loot by remember { mutableStateOf<Items.ChestLoot?>(null) }
    val have = s.item(kind.key)
    val spin = rememberInfiniteTransition(label = "rays").animateFloat(0f, 360f, infiniteRepeatable(tween(20000)), label = "r").value
    Box(Modifier.fillMaxSize().background(ZunoColors.surfaceBase)) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2, size.height / 2)
            for (i in 0 until 18) rotate(spin + i * 20f, c) { drawArc(ZunoColors.feedbackReward.copy(alpha = 0.07f), -5f, 10f, true, topLeft = Offset(c.x - size.width, c.y - size.width), size = androidx.compose.ui.geometry.Size(size.width * 2, size.width * 2)) }
        }
        DesignStage {
            val l = loot
            if (l == null) {
                Box(Modifier.fillMaxSize().pressable(label = "Tap the chest to open it") {
                    if (have <= 0) { nav.back(); return@pressable }
                    fx.claim(); app.audio.play(Cue.ChestOpen)
                    scope.launch {
                        var result: Items.ChestLoot? = null
                        app.store.update { st -> Items.openChest(st, kind, app.time.now(), b)?.let { (x, lt) -> result = lt; x } ?: st }
                        loot = result
                    }
                }) {
                    val bob = rememberInfiniteTransition(label = "bob").animateFloat(0f, -8f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "b").value
                    ZIcon(when (kind) { Items.ChestKind.Epic -> CHEST_EPIC; Items.ChestKind.Bonus -> CHEST_BONUS; else -> CHEST_GOLD }, 180.dp, Modifier.align(Alignment.TopCenter).padding(top = 60.dp).graphicsLayer { translationY = bob * density })
                    Text("TAP TO OPEN", Modifier.align(Alignment.TopCenter).padding(top = 270.dp), style = TextStyle(fontFamily = RussoOne, fontSize = 20.sp, letterSpacing = 3.sp, color = ZunoColors.textPrimary))
                    Text("${kind.label} · $have in your inventory", Modifier.align(Alignment.TopCenter).padding(top = 300.dp), fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSoft)
                }
            } else {
                val shape = l.shapeId.takeIf { it > 0 }?.let { s.shape(it) }
                val cards = l.reward.items().map { (c, n) -> Triple(c, Num.full(n), c.label) } + (if (l.sweep > 0) listOf(Triple(Currency.Cores, "${l.sweep}", "Sweep Ticket")) else emptyList())
                Row(Modifier.padding(start = 80.dp, end = 80.dp, top = 76.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    cards.take(if (shape != null) 3 else 4).forEachIndexed { i, (c, amount, label) -> FlyCard(i) { CurrencyIconFor(c, label); Text(amount, style = TextStyle(fontFamily = RussoOne, fontSize = 22.sp, color = ZunoColors.textPrimary)); Text(label, fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary) } }
                    if (shape != null) FlyCard(3, shape.genome.rarity.frame(), Brush.verticalGradient(listOf(Color(0xFF14264A), ZunoColors.surfaceRaised))) {
                        ShapeFighter(shape.genome, 90.dp, showShadow = false)
                        Text("New Shape!", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ZunoColors.textPrimary)
                        Text(shape.genome.rarity.label, fontFamily = Rubik, fontSize = 12.sp, color = shape.genome.rarity.text())
                    }
                }
                Row(Modifier.align(Alignment.TopCenter).padding(top = 296.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (shape != null) ZButton("See new Shape", { nav.shape(shape.id) }, Modifier.width(160.dp), kind = ButtonKind.Secondary, fontSize = 14.sp)
                    if (s.item(kind.key) > 0) ZButton("Open another (${s.item(kind.key)})", { loot = null }, Modifier.width(200.dp), kind = ButtonKind.Secondary, fontSize = 14.sp)
                    ZButton("Collect all", nav::back, Modifier.width(200.dp), kind = ButtonKind.Reward, fontSize = 14.sp, glow = false)
                }
            }
        }
    }
}

@Composable
private fun CurrencyIconFor(c: Currency, label: String) {
    if (label == "Sweep Ticket") ZIcon(IconSpec(listOf(IconPart(IconPaths.BOLT, Color(0xFFFFC83D), Color(0xFF7A4E00), 1.4f))), 56.dp) else CurrencyIcon(c, 56.dp)
}

@Composable
private fun RowScope.FlyCard(i: Int, border: Color = Color.White.copy(alpha = 0.12f), bg: Brush = Brush.verticalGradient(listOf(ZunoColors.surfaceRaised, ZunoColors.surfaceRaised)), content: @Composable () -> Unit) {
    val skip = com.zunogen.shapelegends.feature.common.skipRewardAnims()
    val a = remember { Animatable(if (skip) 1f else 0f) }
    LaunchedEffect(Unit) { if (skip) return@LaunchedEffect; delay(i * 100L); a.animateTo(1f, tween(400, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))) }
    Column(Modifier.weight(1f).height(190.dp).graphicsLayer { alpha = a.value; translationY = (1 - a.value) * 60 * density; scaleX = 0.8f + 0.2f * a.value; scaleY = 0.8f + 0.2f * a.value }
        .clip(RoundedCornerShape(18.dp)).background(bg).border(2.dp, border, RoundedCornerShape(18.dp)).padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) { content() }
}

/** S84 · Inventory: items, chests, boosts. */
@Composable
fun InventoryScreen(nav: MetaNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val fx = LocalFeedback.current
    val toast = LocalToaster.current
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var sel by rememberSaveable { mutableIntStateOf(0) }
    data class Entry(val name: String, val count: Long, val icon: IconSpec, val desc: String, val cta: String, val act: () -> Unit)
    val tabs = listOf(
        listOf(
            Entry("Forge Core", s.wallet.cores, Currency.Cores.icon, "Forge a brand-new Shape in the Shape Lab.", "Go to Forge") { nav.link("forge") },
            Entry("Essence", s.wallet.essence, Currency.Essence.icon, "Used to Ascend Shapes and upgrade skills. Recycle spare Shapes for more.", "Ascend a Shape") { nav.link("collection") },
            Entry("Arena Ticket", s.wallet.tickets, Currency.Tickets.icon, "One Arena fight. Refills to ${app.balance.arena.ticketsPerDay} every day.", "Go to Arena") { nav.link("arena") },
            Entry("Sweep Ticket", s.item("sweep"), IconSpec(listOf(IconPart(IconPaths.BOLT, Color(0xFFFFC83D), Color(0xFF7A4E00), 1.4f))), "Instantly clear a 3-star stage and get its rewards.", "Pick a stage") { nav.link("campaign") },
        ),
        listOf(
            Entry("Legendary chest", s.item("chest:legendary"), CHEST_GOLD, "Top rewards: Coins, Gems, Forge Cores and a Legendary or Mythic Shape.", "Open chest") { nav.chest("legendary") },
            Entry("Epic chest", s.item("chest:epic"), CHEST_EPIC, "Holds Coins, Gems and an Epic or better Shape.", "Open chest") { nav.chest("epic") },
            Entry("Free chest", s.item("chest:free"), CHEST_GOLD, "A small chest of Coins, Gems and maybe a Shape.", "Open chest") { nav.chest("free") },
            Entry("Bonus chest", s.item("chest:bonus"), CHEST_BONUS, "From season pass bonus tiers. Coins, Essence and maybe a Shape.", "Open chest") { nav.chest("bonus") },
        ),
        listOf(
            Entry("Boost +10%", s.item("boost"), IconSpec(listOf(IconPart("M12 19 V5 M6 11 L12 5 L18 11", stroke = Color(0xFF22C55E), strokeWidth = 3f))), "All your Shapes get +10% stats for one battle. Used from the stage screen.", "Pick a stage") { nav.link("campaign") },
            Entry("Double Coins", s.item("doubleCoins"), Currency.Coins.icon, if (s.doubleCoinsUntil > app.time.now()) "Active: ${Num.short((s.doubleCoinsUntil - app.time.now()) / 1000)} left." else "Earn twice the Coins from battles for 30 minutes.", "Start now") {
                if (s.item("doubleCoins") <= 0) toast.show("You have no Double Coins. Look for them in the Shop's daily deals.")
                else scope.launch { fx.claim(); app.store.update { st -> Items.use(st, "doubleCoins")?.let { x -> x.copy(doubleCoinsUntil = maxOf(x.doubleCoinsUntil, app.time.now()) + 30 * 60_000L) } ?: st }; toast.show("Double Coins on for 30 minutes.") }
            },
        ),
    )
    val list = tabs[tab]
    val cur = list[sel.coerceIn(0, list.lastIndex)]
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(400f, 160f, 420f, 220f, Color(0xFF1E1A52)))) {
        DesignStage {
            ScreenHeader("Inventory", nav::back, "Back", top = 10.dp) {
                Row(Modifier.clip(RoundedCornerShape(12.dp)).background(ZunoColors.surfaceBase).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Items", "Chests", "Boosts").forEachIndexed { i, label ->
                        val on = tab == i
                        Box(Modifier.height(34.dp).clip(RoundedCornerShape(10.dp)).background(if (on) ZunoColors.brandIndigo else Color.Transparent).pressable(role = Role.Tab) { tab = i; sel = 0 }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                            Text(label, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = if (on) Color.White else ZunoColors.textSoft)
                        }
                    }
                }
            }
            Column(Modifier.offset(24.dp, 64.dp).width(420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                list.chunked(3).forEachIndexed { ri, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEachIndexed { ci, e ->
                            val i = ri * 3 + ci
                            val on = i == sel.coerceIn(0, list.lastIndex)
                            val r = RoundedCornerShape(14.dp)
                            Column(Modifier.weight(1f).height(110.dp).clip(r).background(ZunoColors.surfaceRaised).border(2.dp, if (on) ZunoColors.brandEnergy else Color.White.copy(alpha = 0.08f), r)
                                .pressable(label = "${e.name}, ${e.count}") { sel = i }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
                                ZIcon(e.icon, 40.dp)
                                Text(e.name, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ZunoColors.textPrimary)
                                Text("×${Num.compact(e.count)}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.textSecondary)
                            }
                        }
                        repeat(3 - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }
            val r = RoundedCornerShape(18.dp)
            Column(Modifier.align(Alignment.TopEnd).offset((-24).dp, 64.dp).width(316.dp).height(284.dp).clip(r).background(Color(0xEB121933)).border(1.dp, Color.White.copy(alpha = 0.08f), r).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ZIcon(cur.icon, 72.dp)
                Text(cur.name, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ZunoColors.textPrimary)
                Text("You have ${Num.full(cur.count)}", fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSecondary)
                Text(cur.desc, fontFamily = Rubik, fontSize = 13.sp, lineHeight = 19.sp, color = ZunoColors.textSoft, textAlign = TextAlign.Center)
                Box(Modifier.weight(1f))
                ZButton(cur.cta, { if (tab == 1 && cur.count <= 0) toast.show("You have no ${cur.name}s right now.") else cur.act() }, Modifier.fillMaxWidth(), fontSize = 14.sp, glow = false)
            }
        }
    }
}

/** S85 · Get more / purchase confirm: Gem exchanges, or where to earn a currency. */
@Composable
fun PurchaseScreen(what: String, nav: MetaNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val fx = LocalFeedback.current
    val scope = rememberCoroutineScope()
    var bought by rememberSaveable { mutableStateOf(false) }
    val exchange = when (what) { "Coins" -> Shop.Exchange.Coins; "Cores" -> Shop.Exchange.Cores; "Slots" -> Shop.Exchange.Slots; "Tickets" -> Shop.Exchange.Tickets; else -> null }
    val price = exchange?.let { Shop.exchangePrice(it, b) } ?: 0
    val short = exchange == null || s.wallet.gems < price
    Box(Modifier.fillMaxSize().background(ZunoColors.surfaceNight)) {
        DesignStage {
            val r = RoundedCornerShape(20.dp)
            if (!short || bought) {
                Column(Modifier.align(Alignment.TopCenter).padding(top = 40.dp).width(380.dp).clip(r).background(ZunoColors.surfaceRaised).border(1.dp, Color(0x808B5CF6), r).padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (bought) "Done!" else "Buy ${exchange!!.label}?", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = ZunoColors.textPrimary)
                    ZIcon(when (exchange) { Shop.Exchange.Coins -> Currency.Coins.icon; Shop.Exchange.Cores -> Currency.Cores.icon; Shop.Exchange.Tickets -> Currency.Tickets.icon; else -> IconSpec(listOf(IconPart(IconPaths.GRID, fill = ZunoColors.brandLilac))) }, 64.dp)
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PriceRow("Price", "$price Gems")
                        PriceRow("You have", "${Num.full(s.wallet.gems)} Gems")
                        if (!bought) PriceRow("After", "${Num.full(s.wallet.gems - price)} Gems")
                    }
                    if (!bought) Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ZButton("Cancel", nav::back, Modifier.weight(1f), kind = ButtonKind.Secondary, fontSize = 14.sp)
                        ZButton("Buy", {
                            scope.launch { if (applyOp(app) { Shop.exchange(it, exchange!!, b) } == null) { fx.claim(); app.audio.play(Cue.Purchase); bought = true } }
                        }, Modifier.weight(1f), fontSize = 14.sp, glow = false)
                    } else ZButton("Back", nav::back, Modifier.fillMaxWidth(), fontSize = 14.sp, glow = false)
                }
            } else {
                Column(Modifier.align(Alignment.TopCenter).padding(top = 34.dp).width(460.dp).clip(r).background(ZunoColors.surfaceRaised).border(1.dp, Color(0x805EEAD4), r).padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val cur = when (what) { "Coins" -> Currency.Coins; "Cores" -> Currency.Cores; "Essence" -> Currency.Essence; "Tickets" -> Currency.Tickets; else -> Currency.Gems }
                    val title = if (exchange != null) "Not enough Gems" else "Get more ${cur.label}"
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CurrencyIcon(if (exchange != null) Currency.Gems else cur, 44.dp)
                        Column {
                            Text(title, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = ZunoColors.textPrimary)
                            Text(if (exchange != null) "You need ${price - s.wallet.gems} more Gems for ${exchange.label}." else "Everything is earned by playing. Here is where to find it.", fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSoft)
                        }
                    }
                    val sources = when (if (exchange != null) "Gems" else what) {
                        "Coins" -> listOf("Campaign stages" to "campaign", "Daily quests" to "quests", "Tower floors" to "tower", "Shop exchange" to "shop")
                        "Cores" -> listOf("First clears" to "campaign", "Chapter chests" to "campaign", "Daily rewards" to "daily", "Shop exchange" to "shop")
                        "Essence" -> listOf("Recycle Shapes" to "recycle", "Campaign stages" to "campaign", "Season pass" to "season", "Shop deals" to "shop")
                        else -> listOf("Daily rewards" to "daily", "Quest chests" to "quests", "Season pass" to "season", "Achievements" to "achievements")
                    }
                    for (row in sources.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (label, key) ->
                            Row(Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(12.dp)).background(ZunoColors.surfaceSunken).border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                                .pressable(label = label) { nav.link(key) }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(label, Modifier.weight(1f), fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ZunoColors.textPrimary)
                                ZIcon(IconPaths.NEXT, 14.dp, stroke = ZunoColors.brandMint, strokeWidth = 2.4f)
                            }
                        }
                    }
                    ZButton("Close", nav::back, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun PriceRow(k: String, v: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(k, Modifier.weight(1f), fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSecondary)
        Text(v, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.textPrimary)
    }
}

