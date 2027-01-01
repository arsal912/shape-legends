package com.zunogen.shapelegends.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.LocalApp
import com.zunogen.shapelegends.feature.common.DesignStage
import com.zunogen.shapelegends.feature.common.Derived
import com.zunogen.shapelegends.feature.common.saveState
import com.zunogen.shapelegends.feature.shapes.ShapeSort
import com.zunogen.shapelegends.feature.shapes.sortShapes
import com.zunogen.shapelegends.game.model.Element
import com.zunogen.shapelegends.game.model.Formulas
import com.zunogen.shapelegends.game.save.Achievements
import com.zunogen.shapelegends.game.save.GameLogic
import com.zunogen.shapelegends.game.util.Num
import com.zunogen.shapelegends.ui.components.ButtonKind
import com.zunogen.shapelegends.ui.components.Glow
import com.zunogen.shapelegends.ui.components.IconPaths
import com.zunogen.shapelegends.ui.components.LocalFeedback
import com.zunogen.shapelegends.ui.components.LocalToaster
import com.zunogen.shapelegends.ui.components.ScreenHeader
import com.zunogen.shapelegends.ui.components.SectionLabel
import com.zunogen.shapelegends.ui.components.ZButton
import com.zunogen.shapelegends.ui.components.ZDialog
import com.zunogen.shapelegends.ui.components.ZIcon
import com.zunogen.shapelegends.ui.components.IconSquare
import com.zunogen.shapelegends.ui.components.DiceIcon
import androidx.compose.ui.graphics.graphicsLayer
import com.zunogen.shapelegends.ui.components.pressable
import com.zunogen.shapelegends.ui.components.screenBackground
import com.zunogen.shapelegends.ui.fighter.ShapeFighter
import com.zunogen.shapelegends.ui.theme.RussoOne
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoBrush
import com.zunogen.shapelegends.ui.theme.ZunoColors
import com.zunogen.shapelegends.ui.theme.color
import com.zunogen.shapelegends.ui.theme.frame
import com.zunogen.shapelegends.ui.theme.tint
import kotlinx.coroutines.launch

/** Avatar frames from the design: two free, two earned. */
object Frames {
    const val GOLD_LEVEL = 20
    val ALL = listOf("Basic", "Ember", "Gold", "Prism")

    fun brush(name: String): Brush = when (name) {
        "Basic" -> SolidColor(Color(0xFF5C6688))
        "Gold" -> Brush.sweepGradient(listOf(Color(0xFFFFE38A), Color(0xFFB7791F), Color(0xFFFFC83D), Color(0xFFFFE38A)))
        "Prism" -> Brush.sweepGradient(listOf(Color(0xFFFF5A36), Color(0xFFFFD84D), Color(0xFF5EEAD4), Color(0xFF2F8BFF), Color(0xFFB04BFF), Color(0xFFFF5A36)))
        else -> Brush.sweepGradient(listOf(Color(0xFFFF5A36), Color(0xFFFFC83D), Color(0xFFFF8A4C), Color(0xFFE2401F), Color(0xFFFF5A36)))
    }

    /** Why a frame is still locked, or null when the player may use it. */
    fun lock(name: String, s: com.zunogen.shapelegends.game.save.SaveState, b: com.zunogen.shapelegends.game.balance.Balance): String? = when (name) {
        "Gold" -> if (s.profile.level >= GOLD_LEVEL) null else "Reach player Lv $GOLD_LEVEL"
        "Prism" -> if (s.arena.peak >= b.arena.legendStart) null else "Reach Legend rank in the Arena"
        else -> null
    }
}

/** S11 · Profile. Saved on this device only; no account. */
@Composable
fun ProfileScreen(onBack: () -> Unit, onEdit: () -> Unit, onAchievements: () -> Unit) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val avatar = s.shape(s.profile.avatarShapeId) ?: s.leader
    val need = Formulas.playerXpToNext(s.profile.level, b)
    val since = java.time.Instant.ofEpochMilli(s.createdAt).atZone(app.time.zone()).toLocalDate()
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(150f, 190f, 260f, 240f, Color(0xFF2A2166)))) {
        DesignStage {
            ScreenHeader("Profile", onBack, "Back to Home", top = 10.dp, subtitle = "Saved on this device only · no account needed") {
                ZButton("Edit profile", onEdit, kind = ButtonKind.Secondary, height = 40.dp, radius = 12.dp, fontSize = 13.sp, leading = { ZIcon(IconPaths.PENCIL, 14.dp, stroke = ZunoColors.brandMint, strokeWidth = 2.2f) })
            }
            Column(Modifier.offset(24.dp, 64.dp).width(256.dp).height(284.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xE6121933)).border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp)).padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(132.dp).clip(RoundedCornerShape(999.dp)).background(Frames.brush(s.profile.frame)).padding(4.dp)) {
                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(999.dp)).background(ZunoColors.surfaceRaised2), contentAlignment = Alignment.TopCenter) {
                        avatar?.let { ShapeFighter(it.genome, 140.dp, Modifier.requiredSize(140.dp, 154.dp), skin = it.skin, showShadow = false) }
                    }
                }
                Text(s.profile.name, style = TextStyle(fontFamily = RussoOne, fontSize = 24.sp, color = ZunoColors.textPrimary))
                Box(Modifier.height(22.dp).clip(RoundedCornerShape(999.dp)).background(Color(0xFF2A1F05)).border(1.dp, ZunoColors.feedbackReward, RoundedCornerShape(999.dp)).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                    Text(s.profile.title, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.feedbackRewardSoft)
                }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Lv ${s.profile.level}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.brandMint)
                    com.zunogen.shapelegends.ui.components.Bar(s.profile.xp.toFloat() / need, Modifier.weight(1f), fill = ZunoBrush.xp)
                    Text("${Num.compact(s.profile.xp)} / ${Num.compact(need)}", fontFamily = Rubik, fontSize = 11.sp, color = ZunoColors.textSecondary)
                }
                Text("${s.profile.frame} frame · Playing since ${since.month.name.lowercase().replaceFirstChar { it.uppercase() }.take(3)} ${since.dayOfMonth}, ${since.year}", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
            }
            val winPct = if (s.stats.battles > 0) (s.stats.wins * 100 / s.stats.battles) else 0
            val stats = listOf(
                Triple("Battles", Num.compact(s.stats.battles), ""), Triple("Wins", Num.compact(s.stats.wins), "$winPct%"),
                Triple("Highest stage", if (s.campaign.next > 0) Derived.stageLabel(s.campaign.next - 1, b) else "—", ""),
                Triple("Best Tower floor", if (s.tower.best > 0) Num.compact(s.tower.best) else "—", ""),
                Triple("Arena peak", if (Derived.unlocked(b.features.arena, s)) "${s.arena.peak}" else "—", if (Derived.unlocked(b.features.arena, s)) "" else "locked"),
                Triple("Shapes found", Num.compact(maxOf(s.stats.shapesFound, s.shapes.size.toLong())), ""),
            )
            Column(Modifier.align(Alignment.TopEnd).offset((-24).dp, 64.dp).width(480.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                stats.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (k, v, sub) ->
                            Column(Modifier.weight(1f).height(64.dp).clip(RoundedCornerShape(14.dp)).background(ZunoColors.surfaceRaised).border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
                                Text(k, fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(v, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = ZunoColors.textPrimary)
                                    if (sub.isNotEmpty()) Text(sub, Modifier.padding(bottom = 2.dp), fontFamily = Rubik, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = ZunoColors.brandMint)
                                }
                            }
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().height(136.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xE6121933)).border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        SectionLabel("SHOWCASE", Modifier.weight(1f))
                        Text("All achievements", Modifier.pressable(onClick = onAchievements).padding(horizontal = 10.dp, vertical = 8.dp), fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ZunoColors.textLink)
                    }
                    val best = Achievements.ALL.map { it to Achievements.claimedTier(s, it) }.filter { it.second > 0 }.sortedByDescending { it.second }.take(3)
                    if (best.isEmpty()) Text("Claim achievement tiers and your best three show here.", fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSecondary)
                    else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        best.forEach { (a, tier) ->
                            Row(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(ZunoColors.surfaceSunken).padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.size(36.dp).clip(RoundedCornerShape(999.dp)).background(if (tier > 4) ZunoColors.feedbackReward else if (tier > 2) Color(0xFFCBD5E1) else Color(0xFFD6A36B)), contentAlignment = Alignment.Center) {
                                    Text("$tier", fontFamily = RussoOne, fontSize = 15.sp, color = ZunoColors.feedbackRewardInk)
                                }
                                Column {
                                    Text(a.name, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.textPrimary, maxLines = 1)
                                    Text("${Num.compact(Achievements.threshold(tier - 1))} ${a.desc}", fontFamily = Rubik, fontSize = 11.sp, color = ZunoColors.textSecondary, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** S12 · Edit profile: name, avatar, frame, title. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun EditProfileScreen(onDone: () -> Unit, onMoreAvatars: () -> Unit) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val toast = LocalToaster.current
    val fx = LocalFeedback.current
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(s.profile.name) }
    var avatar by rememberSaveable { mutableLongStateOf(s.profile.avatarShapeId.takeIf { s.shape(it) != null } ?: (s.leader?.id ?: 0)) }
    var frame by rememberSaveable { mutableStateOf(s.profile.frame) }
    var title by rememberSaveable { mutableStateOf(s.profile.title) }
    val check = GameLogic.checkName(name)
    val av = s.shape(avatar)
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(130f, 190f, 240f, 220f, Color(0xFF2A2166)))) {
        DesignStage {
            ScreenHeader("Edit profile", onDone, "Cancel", top = 10.dp)
            Column(Modifier.offset(24.dp, 64.dp).width(216.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xE6121933)).border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp)).padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(110.dp).clip(RoundedCornerShape(999.dp)).background(Frames.brush(frame)).padding(4.dp)) {
                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(999.dp)).background(ZunoColors.surfaceRaised2), contentAlignment = Alignment.TopCenter) {
                        av?.let { ShapeFighter(it.genome, 116.dp, Modifier.requiredSize(116.dp, 127.6.dp), skin = it.skin, showShadow = false) }
                    }
                }
                val fr = RoundedCornerShape(12.dp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BasicTextField(name, { name = it.take(12) }, singleLine = true, textStyle = TextStyle(fontFamily = RussoOne, fontSize = 17.sp, color = ZunoColors.textPrimary),
                        cursorBrush = SolidColor(ZunoColors.brandEnergy),
                        modifier = Modifier.weight(1f).height(44.dp).clip(fr).background(ZunoColors.surfaceBase).border(1.dp, if (check.ok) Color(0x994ADE80) else Color(0xCCFCA5A5), fr).semantics { contentDescription = "Player name" },
                        decorationBox = { inner -> Box(Modifier.fillMaxSize().padding(horizontal = 10.dp), contentAlignment = Alignment.CenterStart) { inner() } })
                    IconSquare(DiceIcon, "Random name", {
                        name = GameLogic.NAME_IDEAS[Math.floorMod(System.nanoTime(), GameLogic.NAME_IDEAS.size.toLong()).toInt()]
                    }, size = 44.dp, iconSize = 22.dp, radius = 12.dp, background = ZunoColors.surfaceRaised2)
                }
                Text(when (check) { GameLogic.NameCheck.Ok -> "Looks great!"; GameLogic.NameCheck.TooShort -> "At least 3 characters"; GameLogic.NameCheck.TooLong -> "12 characters at most"; GameLogic.NameCheck.BadChars -> "Letters, numbers and spaces only"; GameLogic.NameCheck.Blocked -> "Please choose a different name" },
                    fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = if (check.ok) ZunoColors.feedbackSuccessSoft else ZunoColors.feedbackDangerSoft)
                Text(title, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.feedbackRewardSoft)
            }
            Column(Modifier.align(Alignment.TopEnd).offset((-24).dp, 64.dp).width(520.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("AVATAR · ANY SHAPE YOU OWN")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Strongest six, always including the current pick (which may come from a Shape's detail page).
                    val top = sortShapes(s.shapes, ShapeSort.Power, app.balance).take(6)
                    val shown = if (av == null || top.any { it.id == av.id }) top else top.take(5) + av
                    shown.forEach { sh ->
                        val on = sh.id == avatar
                        Box(Modifier.size(48.dp).clip(RoundedCornerShape(999.dp)).background(ZunoColors.surfaceRaised2).border(3.dp, if (on) ZunoColors.brandEnergy else sh.genome.rarity.frame(), RoundedCornerShape(999.dp))
                            .pressable(role = Role.RadioButton, label = "Avatar ${sh.genome.name}") { avatar = sh.id }, contentAlignment = Alignment.TopCenter) {
                            ShapeFighter(sh.genome, 54.dp, Modifier.requiredSize(54.dp, 59.4.dp), skin = sh.skin, showShadow = false)
                        }
                    }
                    ZButton("More…", onMoreAvatars, kind = ButtonKind.Ghost, height = 48.dp, radius = 12.dp, fontSize = 13.sp)
                }
                SectionLabel("FRAME")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Frames.ALL.forEach { f ->
                        val on = f == frame
                        val lock = Frames.lock(f, s, app.balance)
                        Row(Modifier.height(44.dp).graphicsLayer { alpha = if (lock != null) 0.6f else 1f }.clip(RoundedCornerShape(12.dp)).background(ZunoColors.surfaceRaised)
                            .border(2.dp, if (on) ZunoColors.brandEnergy else Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                            .pressable(role = Role.RadioButton, label = if (lock != null) "$f frame, locked. $lock" else "$f frame") { if (lock != null) toast.show("$lock to unlock this frame.") else frame = f }
                            .padding(start = 6.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(28.dp).clip(RoundedCornerShape(999.dp)).background(Frames.brush(f)))
                            Text(if (lock != null) "$f · locked" else f, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = if (lock != null) ZunoColors.textSecondary else ZunoColors.textPrimary)
                        }
                    }
                }
                SectionLabel("TITLE")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val all = GameLogic.TITLES.entries.map { it.key to it.value }
                    val nextLocked = all.firstOrNull { it.second !in s.profile.titles }
                    // Earned season titles ("Ember Rift Veteran") follow the level ladder.
                    val extra = s.profile.titles.filter { t -> all.none { it.second == t } }.sorted().map { 0 to it }
                    (all.filter { it.second in s.profile.titles || it == nextLocked } + extra).forEach { (lv, t) ->
                        val have = t in s.profile.titles
                        val on = t == title
                        Box(Modifier.height(36.dp).clip(RoundedCornerShape(999.dp)).background(if (on) Color(0xFF2A1F05) else ZunoColors.surfaceBase)
                            .border(1.dp, if (on) ZunoColors.feedbackReward else Color.White.copy(alpha = if (have) 0.16f else 0.08f), RoundedCornerShape(999.dp))
                            .pressable(role = Role.RadioButton, label = if (have) t else "$t, unlocks at level $lv") { if (have) title = t else toast.show("$t unlocks at player level $lv.") }.padding(horizontal = 9.dp),
                            contentAlignment = Alignment.Center) {
                            Text(if (have) t else "$t · Lv $lv", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = if (on) ZunoColors.feedbackRewardSoft else if (have) ZunoColors.textSoft else ZunoColors.textDisabled)
                        }
                    }
                }
            }
            Row(Modifier.align(Alignment.TopEnd).offset((-24).dp, 304.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ZButton("Cancel", onDone, Modifier.width(140.dp), kind = ButtonKind.Secondary, fontSize = 14.sp)
                ZButton("Save", {
                    fx.confirm()
                    scope.launch {
                        app.store.update { st -> st.copy(profile = st.profile.copy(name = name.trim(), avatarShapeId = avatar, frame = frame, title = title)) }
                        onDone()
                    }
                }, Modifier.width(180.dp), fontSize = 14.sp, glow = false, enabled = check.ok, onDisabledClick = { toast.show("Fix the name first.") })
            }
        }
    }
}

/** S16 · A feature just unlocked (shown once per feature). */
@Composable
fun FeatureUnlockDialog(feature: String, onGo: () -> Unit, onLater: () -> Unit) {
    val (title, body) = when (feature) {
        "tower" -> "Endless Tower" to "Climb floor after floor against tougher teams. Every 10th floor is a boss with a milestone reward."
        "challenges" -> "Challenges" to "New daily challenges with special rules, a weekly gauntlet and a rotating 3-day trial."
        "arena" -> "Arena" to "Fight rival players' teams, climb from Bronze to Legend and earn Coins and Season XP."
        "fusion" -> "Fusion" to "Combine two Shapes into a new one that inherits traits from both parents."
        "forge" -> "Forge" to "Spend Forge Cores to create brand-new Shapes. One forge a day is free."
        "quests" -> "Quests" to "Daily and weekly quests with activity chests."
        "recycle" -> "Recycle" to "Turn spare Shapes into Essence for Ascend and skill upgrades."
        "season" -> "Seasons" to "28-day seasons with a free pass, missions and a local leaderboard."
        else -> feature.replaceFirstChar { it.uppercase() } to "A new feature is ready."
    }
    ZDialog(onLater, width = 400.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(ZunoBrush.primaryButton), contentAlignment = Alignment.Center) { ZIcon(IconPaths.STAR_BIG, 28.dp, fill = Color.White) }
            Column {
                Text("NEW FEATURE", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 2.sp, color = ZunoColors.brandMint)
                Text(title, style = TextStyle(fontFamily = RussoOne, fontSize = 24.sp, color = ZunoColors.textPrimary))
            }
        }
        Text(body, fontFamily = Rubik, fontSize = 13.sp, lineHeight = 19.sp, color = ZunoColors.textSoft)
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ZButton("Later", onLater, Modifier.weight(1f), kind = ButtonKind.Secondary, fontSize = 14.sp)
            ZButton("Try it now", onGo, Modifier.weight(1f), fontSize = 14.sp, glow = false)
        }
    }
}
