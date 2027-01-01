package com.zunogen.shapelegends.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.LocalApp
import com.zunogen.shapelegends.feature.common.DesignStage
import com.zunogen.shapelegends.feature.common.Derived
import com.zunogen.shapelegends.feature.common.at
import com.zunogen.shapelegends.feature.common.atRight
import com.zunogen.shapelegends.feature.common.saveState
import com.zunogen.shapelegends.game.model.Formulas
import com.zunogen.shapelegends.game.util.Num
import com.zunogen.shapelegends.game.util.localDay
import com.zunogen.shapelegends.game.util.weekKey
import com.zunogen.shapelegends.game.util.dayOf
import com.zunogen.shapelegends.ui.components.Badge
import com.zunogen.shapelegends.ui.components.Bar
import com.zunogen.shapelegends.ui.components.ButtonKind
import com.zunogen.shapelegends.ui.components.Currency
import com.zunogen.shapelegends.ui.components.CurrencyPill
import com.zunogen.shapelegends.ui.components.DesignDecor
import com.zunogen.shapelegends.ui.components.Glow
import com.zunogen.shapelegends.ui.components.IconPart
import com.zunogen.shapelegends.ui.components.IconPaths
import com.zunogen.shapelegends.ui.components.IconSquare
import com.zunogen.shapelegends.ui.components.LocalToaster
import com.zunogen.shapelegends.ui.components.ZButton
import com.zunogen.shapelegends.ui.components.ZDialog
import com.zunogen.shapelegends.ui.components.ZIcon
import com.zunogen.shapelegends.ui.components.pressable
import com.zunogen.shapelegends.ui.components.screenBackground
import com.zunogen.shapelegends.ui.fighter.ShapeFighter
import com.zunogen.shapelegends.ui.fighter.ShapeFighterCard
import com.zunogen.shapelegends.ui.theme.RussoOne
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoColors
import com.zunogen.shapelegends.ui.theme.color
import com.zunogen.shapelegends.ui.theme.frame

/** Where Home can navigate. Each maps to a design screen. */
interface HomeNav {
    fun profile(); fun settings(); fun purchase(currency: String)
    fun quests(); fun daily(); fun inbox(); fun shop()
    fun collection(); fun team(); fun shapeLab()
    fun season(); fun campaign(); fun tower(); fun arena(); fun challenges()
    fun battle(stage: Long); fun exit()
}

/** S10 · Home. */
@Composable
fun HomeScreen(nav: HomeNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val toast = LocalToaster.current
    var exitOpen by rememberSaveable { mutableStateOf(false) }
    BackHandler(!exitOpen) { exitOpen = true }

    val leader = s.leader ?: return
    val season = remember(s.installSalt, app.time.now() / 3_600_000) { Derived.season(app, s) }
    val seasonTier = (s.season.xp / b.season.xpPerTier).coerceAtMost(b.season.passTiers.toLong()).toInt()
    val chapter = s.campaign.next / b.campaign.stagesPerChapter
    val cleared = (s.campaign.next % b.campaign.stagesPerChapter).toInt()
    val chapterName = remember(chapter, s.installSalt) { Derived.chapterName(chapter, s) }
    val xpNeed = Formulas.playerXpToNext(s.profile.level, b)
    val g = b.features

    Box(
        Modifier.fillMaxSize().screenBackground(
            ZunoColors.surfaceBase,
            Glow(260f, 190f, 300f, 220f, Color(0xFF2A2166)),
            Glow(690f, 330f, 260f, 200f, Color(0x594F46E5)),
        ),
    ) {
        DesignStage {
            DesignDecor(
                listOf(
                    IconPart("M150 300 L200 214 L250 300 Z", stroke = Color.White, strokeWidth = 2f, alpha = 0.05f),
                    IconPart("M330 120 L372 96 L414 120 L414 168 L372 192 L330 168 Z", stroke = Color.White, strokeWidth = 2f, alpha = 0.05f),
                    IconPart("M84 132 A34 34 0 1 0 152 132 A34 34 0 1 0 84 132 Z", stroke = Color.White, strokeWidth = 2f, alpha = 0.04f),
                    IconPart("M148 232 A112 20 0 1 0 372 232 A112 20 0 1 0 148 232 Z", fill = ZunoColors.surfaceRaised),
                    IconPart("M148 228 A112 20 0 1 0 372 228 A112 20 0 1 0 148 228 Z", stroke = Color(0xFF5EEAD4), strokeWidth = 2f, alpha = 0.55f),
                    IconPart("M176 228 A84 12 0 1 0 344 228 A84 12 0 1 0 176 228 Z", fill = Color(0x1A5EEAD4)),
                ),
                center = false,
            )

            // Header: profile chip, currencies, settings.
            Row(Modifier.padding(horizontal = 24.dp).at(0.dp, 12.dp).fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                val pill = RoundedCornerShape(999.dp)
                Row(
                    Modifier.height(44.dp).clip(pill).background(Color(0xD9121933)).border(1.dp, ZunoColors.lineDefault, pill)
                        .pressable(label = "Open profile") { nav.profile() }.padding(start = 2.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val avatar = s.shape(s.profile.avatarShapeId) ?: leader
                    Box(Modifier.size(40.dp).clip(pill).background(ZunoColors.surfaceRaised2).border(2.dp, com.zunogen.shapelegends.feature.profile.Frames.brush(s.profile.frame), pill), contentAlignment = Alignment.TopCenter) {
                        ShapeFighter(avatar.genome, 46.dp, Modifier.requiredSize(46.dp, 50.6.dp), skin = avatar.skin, showShadow = false)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(s.profile.name, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = ZunoColors.textPrimary)
                            Text("Lv ${s.profile.level}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.brandMint)
                        }
                        Bar(s.profile.xp.toFloat() / xpNeed, Modifier.width(96.dp), height = 5.dp, label = "Level progress")
                    }
                }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                    CurrencyPill(Currency.Coins, s.wallet.coins, { nav.purchase("Coins") })
                    CurrencyPill(Currency.Gems, s.wallet.gems, { nav.purchase("Gems") })
                    CurrencyPill(Currency.Cores, s.wallet.cores, { nav.purchase("Cores") })
                    IconSquare(IconPaths.SETTINGS, "Settings", nav::settings, iconSize = 22.dp, strokeWidth = 1.8f)
                }
            }

            // Daily activities rail.
            Column(Modifier.at(24.dp, 72.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val day = app.time.localDay(); val week = app.time.weekKey()
                RailButton("Quests", IconPaths.QUESTS, com.zunogen.shapelegends.game.save.Quests.readyCount(s, day, week, b), nav::quests)
                val loginWeek = com.zunogen.shapelegends.game.save.DailyLogin.cycleStart(day, app.time.dayOf(s.createdAt))
                RailButton("Daily", IconPaths.CALENDAR, if (com.zunogen.shapelegends.game.save.DailyLogin.available(s, day, loginWeek)) 1 else 0, nav::daily)
                RailButton("Inbox", IconPaths.MAIL, Derived.inboxUnclaimed(s), nav::inbox)
                RailButton("Shop", IconPaths.BAG, 0, nav::shop)
            }

            // Hero and team power.
            Box(Modifier.at(160.dp, 64.dp).width(200.dp), contentAlignment = Alignment.TopCenter) {
                ShapeFighterCard(leader.genome, 160.dp, animate = true, skin = leader.skin)
            }
            val chip = RoundedCornerShape(999.dp)
            Row(
                Modifier.at(96.dp, 70.dp).height(22.dp).clip(chip).background(Color(0xE6121933)).border(1.dp, Color(0x73FFC83D), chip).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ZIcon(IconPaths.BOLT, 12.dp, fill = ZunoColors.feedbackReward)
                Text(Num.compact(s.teamPower(b)), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.feedbackRewardSoft)
            }

            Row(Modifier.at(88.dp, 300.dp).width(344.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeSecondary("Shapes", IconPaths.GRID, nav::collection)
                HomeSecondary("Team", IconPaths.TEAM, nav::team)
                HomeSecondary("Shape Lab", IconPaths.FLASK, nav::shapeLab)
            }

            // Right column: season, modes, battle.
            Column(atRight(24.dp, 64.dp).width(328.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val left = Derived.seasonSecondsLeft(app, season)
                val shape16 = RoundedCornerShape(16.dp)
                val ec = season.element.color()
                Row(
                    Modifier.fillMaxWidth().height(60.dp).clip(shape16)
                        .background(Brush.horizontalGradient(0f to ec.copy(alpha = 0.35f), 0.7f to Color(0xE6121933)))
                        .border(1.dp, ec.copy(alpha = 0.45f), shape16)
                        .pressable(label = "Season ${season.number}, ${season.name}, tier $seasonTier of ${b.season.passTiers}, ${Num.short(left)} left") { nav.season() }
                        .padding(start = 10.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SeasonEmblem(ec, 40.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("SEASON ${season.number} · ${season.name.uppercase()}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp, color = ec.copy(alpha = 0.9f).compositeOverWhite(0.35f), maxLines = 1)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Tier $seasonTier / ${b.season.passTiers}", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = ZunoColors.textPrimary)
                            Bar(seasonTier.toFloat() / b.season.passTiers, ec, Modifier.width(110.dp))
                        }
                    }
                    val pill = RoundedCornerShape(999.dp)
                    Box(Modifier.height(24.dp).clip(pill).background(ZunoColors.surfaceBase).border(1.dp, Color.White.copy(alpha = 0.14f), pill).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                        Text(Num.short(left), fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = ZunoColors.textPrimary)
                    }
                }
                val seasonReady = remember(s.season, s.campaign.next) {
                    com.zunogen.shapelegends.game.save.SeasonLogic.readyCount(s, b) + com.zunogen.shapelegends.game.save.SeasonLogic.missionsReady(s, app.time.localDay(), b)
                }
                if (seasonReady > 0) Box(Modifier.fillMaxWidth().height(0.dp)) {
                    com.zunogen.shapelegends.ui.components.Badge(seasonReady, Modifier.align(Alignment.TopEnd).offset(6.dp, (-66).dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModeTile("Campaign", "Chapter ${chapter + 1} · $cleared/${b.campaign.stagesPerChapter}", IconPaths.FLAG, Color(0xFF2E2A7A), ZunoColors.brandLilac, true, 0, nav::campaign, "Campaign, chapter ${chapter + 1}, $cleared of ${b.campaign.stagesPerChapter} stages cleared")
                    val towerOpen = Derived.unlocked(g.tower, s)
                    ModeTile("Tower", if (towerOpen) "Best floor ${s.tower.best}" else "Locked · ${Derived.gateLabel(g.tower, b)}", IconPaths.TOWER, Color(0xFF0E3A44), ZunoColors.brandMint, towerOpen, 0,
                        { if (towerOpen) nav.tower() else toast.show("Tower unlocks at ${Derived.gateLabel(g.tower, b)}.") }, "Endless Tower")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val arenaOpen = Derived.unlocked(g.arena, s)
                    ModeTile("Arena", if (arenaOpen) "Rating ${s.arena.rating}" else "Locked · ${Derived.gateLabel(g.arena, b)}", IconPaths.LOCK.takeIf { !arenaOpen } ?: IconPaths.SWORD, if (arenaOpen) Color(0xFF3A1A14) else ZunoColors.surfaceRaised2, if (arenaOpen) Color(0xFFFF8A4C) else ZunoColors.textLabel, arenaOpen, 0,
                        { if (arenaOpen) nav.arena() else toast.show("Arena unlocks at ${Derived.gateLabel(g.arena, b)}. Preview it from Battle modes.") }, "Arena")
                    val chOpen = Derived.unlocked(g.challenges, s)
                    ModeTile("Challenges", if (chOpen) "3 new today" else "Locked · ${Derived.gateLabel(g.challenges, b)}", IconPaths.BOLT, Color(0xFF3A2A08), ZunoColors.feedbackReward, chOpen, if (chOpen) 3 else 0,
                        { if (chOpen) nav.challenges() else toast.show("Challenges unlock at ${Derived.gateLabel(g.challenges, b)}.") }, "Challenges")
                }
                val shape20 = RoundedCornerShape(20.dp)
                val stageLabel = Derived.stageLabel(s.campaign.next, b)
                Row(
                    Modifier.fillMaxWidth().height(84.dp)
                        .shadow(16.dp, shape20, ambientColor = ZunoColors.brandViolet, spotColor = ZunoColors.brandViolet)
                        .clip(shape20).background(Brush.verticalGradient(listOf(ZunoColors.brandViolet, ZunoColors.brandIndigo)))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), shape20)
                        .pressable(label = "Battle, Stage $stageLabel") { nav.battle(s.campaign.next) }
                        .padding(start = 20.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("BATTLE", style = TextStyle(fontFamily = RussoOne, fontSize = 30.sp, lineHeight = 32.sp, letterSpacing = 1.sp, color = Color.White))
                        Text("Chapter ${chapter + 1} · Stage ${cleared + 1} · $chapterName", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = Color(0xFFE6E1FF), maxLines = 1)
                    }
                    val c = RoundedCornerShape(999.dp)
                    Box(Modifier.size(52.dp).clip(c).background(Color.White.copy(alpha = 0.16f)).border(1.dp, Color.White.copy(alpha = 0.35f), c), contentAlignment = Alignment.Center) {
                        ZIcon(IconPaths.PLAY, 22.dp, fill = Color.White)
                    }
                }
            }
        }
        if (exitOpen) ExitConfirm(onStay = { exitOpen = false }, onExit = nav::exit)
    }
}


private fun Color.compositeOverWhite(amount: Float): Color =
    Color(red + (1 - red) * amount, green + (1 - green) * amount, blue + (1 - blue) * amount, 1f)

@Composable
fun SeasonEmblem(color: Color, size: Dp) {
    ZIcon(
        com.zunogen.shapelegends.ui.components.IconSpec(
            listOf(
                IconPart("M20 2 L36 11 L36 29 L20 38 L4 29 L4 11 Z", fill = color.copy(alpha = 0.18f).compositeOver(ZunoColors.surfaceNight), stroke = color, strokeWidth = 2f),
                IconPart("M20 9 C22 14 27 16 27 22 A7 7 0 0 1 13 22 C13 18 16 17 16.5 13 C18 16 19 16.5 20 17 C20.4 14 19 11.5 20 9 Z", fill = color),
            ),
            viewBox = 40f,
        ),
        size,
    )
}

private fun Color.compositeOver(bg: Color): Color =
    Color(red * alpha + bg.red * (1 - alpha), green * alpha + bg.green * (1 - alpha), blue * alpha + bg.blue * (1 - alpha), 1f)

@Composable
private fun RailButton(label: String, icon: String, badge: Int, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(Modifier.size(56.dp)) {
        Column(
            Modifier.fillMaxSize().clip(shape).background(Color(0xD9121933)).border(1.dp, ZunoColors.lineDefault, shape)
                .pressable(label = if (badge > 0) "$label, $badge new" else label, onClick = onClick),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            ZIcon(icon, 22.dp, stroke = ZunoColors.textPrimary, strokeWidth = 1.8f)
            Text(label, fontFamily = Rubik, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = ZunoColors.textPrimary)
        }
        Badge(badge, Modifier.align(Alignment.TopEnd).offset(5.dp, (-5).dp))
    }
}

@Composable
private fun RowScope.HomeSecondary(label: String, icon: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.weight(1f).height(44.dp).clip(shape).background(ZunoColors.surfaceRaised2).border(1.dp, Color.White.copy(alpha = 0.14f), shape).pressable(onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        ZIcon(icon, 18.dp, stroke = ZunoColors.brandMint, strokeWidth = 1.9f)
        Text(label, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ZunoColors.textPrimary)
    }
}

@Composable
private fun RowScope.ModeTile(title: String, sub: String, icon: String, iconBg: Color, iconStroke: Color, open: Boolean, badge: Int, onClick: () -> Unit, label: String) {
    val shape = RoundedCornerShape(14.dp)
    Box(Modifier.weight(1f).height(56.dp)) {
        Row(
            Modifier.fillMaxSize().clip(shape).background(if (open) Color(0xE6121933) else Color(0x8C121933))
                .border(1.dp, Color.White.copy(alpha = if (open) 0.12f else 0.18f), shape)
                .pressable(label = if (open) "$label, $sub" else "$label, locked, ${sub.substringAfter("· ")}", onClick = onClick).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(iconBg), contentAlignment = Alignment.Center) {
                ZIcon(if (open) icon else IconPaths.LOCK, 20.dp, stroke = iconStroke, strokeWidth = 1.9f)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = if (open) ZunoColors.textPrimary else ZunoColors.textSecondary, maxLines = 1)
                Text(sub, fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Visible)
            }
        }
        Badge(badge, Modifier.align(Alignment.TopEnd).offset(5.dp, (-5).dp))
    }
}

/** S15 · Leave Shape Legends? */
@Composable
fun ExitConfirm(onStay: () -> Unit, onExit: () -> Unit) {
    BackHandler { onStay() }
    ZDialog(onStay, width = 380.dp, scrim = Color(0xC7050814)) {
        Text("Leave Shape Legends?", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = ZunoColors.textPrimary)
        Text("Your progress is saved on this device. Your daily reward resets at midnight.", fontFamily = Rubik, fontSize = 13.sp, lineHeight = 19.sp, color = ZunoColors.textSoft)
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ZButton("Keep playing", onStay, Modifier.weight(1f), fontSize = 14.sp, glow = false)
            ZButton("Exit", onExit, Modifier.weight(1f), kind = ButtonKind.Secondary, fontSize = 14.sp)
        }
    }
}

