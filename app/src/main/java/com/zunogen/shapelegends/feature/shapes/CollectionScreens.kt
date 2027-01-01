package com.zunogen.shapelegends.feature.shapes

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
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.LocalApp
import com.zunogen.shapelegends.feature.common.DesignStage
import com.zunogen.shapelegends.feature.common.saveState
import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.model.Element
import com.zunogen.shapelegends.game.model.Formulas
import com.zunogen.shapelegends.game.model.Pose
import com.zunogen.shapelegends.game.save.OwnedShape
import com.zunogen.shapelegends.game.save.SaveState
import com.zunogen.shapelegends.game.save.ShapeOps
import com.zunogen.shapelegends.game.util.Num
import com.zunogen.shapelegends.ui.components.ButtonKind
import com.zunogen.shapelegends.ui.components.Glow
import com.zunogen.shapelegends.ui.components.IconPart
import com.zunogen.shapelegends.ui.components.IconPaths
import com.zunogen.shapelegends.ui.components.IconSpec
import com.zunogen.shapelegends.ui.components.IconSquare
import com.zunogen.shapelegends.ui.components.LocalToaster
import com.zunogen.shapelegends.ui.components.ScreenHeader
import com.zunogen.shapelegends.ui.components.Tag
import com.zunogen.shapelegends.ui.components.ZButton
import com.zunogen.shapelegends.ui.components.ZIcon
import com.zunogen.shapelegends.ui.components.pressable
import com.zunogen.shapelegends.ui.components.screenBackground
import com.zunogen.shapelegends.ui.fighter.ShapeFighter
import com.zunogen.shapelegends.ui.fighter.ShapeFighterCard
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoColors
import com.zunogen.shapelegends.ui.theme.color
import com.zunogen.shapelegends.ui.theme.frame
import com.zunogen.shapelegends.ui.theme.text
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class ShapeSort(val label: String) { Power("Power"), Level("Level"), Rarity("Rarity"), Newest("Newest") }

fun sortShapes(list: List<OwnedShape>, sort: ShapeSort, b: Balance): List<OwnedShape> = when (sort) {
    ShapeSort.Power -> list.sortedByDescending { it.power(b) }
    ShapeSort.Level -> list.sortedWith(compareByDescending<OwnedShape> { it.level }.thenByDescending { it.power(b) })
    ShapeSort.Rarity -> list.sortedWith(compareByDescending<OwnedShape> { it.genome.rarity.ordinal }.thenByDescending { it.power(b) })
    ShapeSort.Newest -> list.sortedByDescending { it.id }
}

fun canLevel(sh: OwnedShape, s: SaveState, b: Balance) = sh.level < sh.levelCap(b) && s.wallet.coins >= Formulas.levelCost(sh.level, 1, b)

/** A chip used by filter rows. */
@Composable
fun FilterChip(label: String, on: Boolean, height: Dp = 30.dp, onClick: () -> Unit) {
    val chip = RoundedCornerShape(999.dp)
    Box(
        Modifier.height(height).clip(chip).background(if (on) Color(0xFF2E2A7A) else ZunoColors.surfaceBase).border(1.dp, if (on) Color(0xFF8B5CF6) else Color.White.copy(alpha = 0.16f), chip)
            .pressable(role = Role.Tab, label = label) { onClick() }.padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = if (on) Color.White else ZunoColors.textSoft) }
}

/** Header pill button ("Shapedex", "Recycle"). */
@Composable
fun HeaderLink(label: String, onClick: () -> Unit, bg: Color = ZunoColors.surfaceRaised2, border: Color = Color.White.copy(alpha = 0.16f), fg: Color = ZunoColors.textPrimary) {
    val r = RoundedCornerShape(12.dp)
    Box(Modifier.height(40.dp).clip(r).background(bg).border(1.dp, border, r).pressable(onClick = onClick).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
        Text(label, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = fg)
    }
}

/** S40 · Collection. */
@Composable
fun CollectionScreen(onBack: () -> Unit, onShape: (Long) -> Unit, onShapedex: () -> Unit, onRecycle: () -> Unit) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    var el by rememberSaveable { mutableIntStateOf(-1) }
    var teamOnly by rememberSaveable { mutableStateOf(false) }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var q by rememberSaveable { mutableStateOf("") }
    val query = q.trim().lowercase()
    val list = remember(s.shapes, el, teamOnly, sort, query, s.team) {
        sortShapes(s.shapes.filter { sh ->
            (el < 0 || sh.genome.element.ordinal == el) && (!teamOnly || sh.id in s.team) &&
                (query.isEmpty() || "${sh.genome.name} ${sh.genome.element.label} ${sh.genome.shapeClass.label} ${sh.genome.rarity.label}".lowercase().contains(query))
        }, ShapeSort.entries[sort], b)
    }
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(400f, 100f, 420f, 200f, Color(0xFF1A1F48)))) {
        DesignStage {
            ScreenHeader("Shapes", onBack, "Back to Home", top = 10.dp) {
                Box(Modifier.height(24.dp).clip(RoundedCornerShape(999.dp)).background(ZunoColors.surfaceRaised).border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(999.dp)).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                    Text("${s.shapes.size} / ${s.slots}", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = ZunoColors.textSoft)
                }
                Box(Modifier.weight(1f))
                val fr = RoundedCornerShape(12.dp)
                BasicTextField(
                    q, { q = it.take(24) }, singleLine = true,
                    textStyle = TextStyle(fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textPrimary), cursorBrush = SolidColor(ZunoColors.brandEnergy),
                    modifier = Modifier.width(170.dp).height(40.dp).clip(fr).background(ZunoColors.surfaceBase).border(1.dp, Color.White.copy(alpha = 0.16f), fr).semantics { contentDescription = "Search Shapes" },
                    decorationBox = { inner -> Box(Modifier.fillMaxSize().padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) { if (q.isEmpty()) Text("Search element, class…", fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textLabel); inner() } },
                )
                val sr = RoundedCornerShape(12.dp)
                Row(
                    Modifier.height(40.dp).clip(sr).background(ZunoColors.surfaceRaised2).border(1.dp, Color.White.copy(alpha = 0.16f), sr)
                        .pressable(label = "Sort by ${ShapeSort.entries[sort].label}. Tap to change") { sort = (sort + 1) % ShapeSort.entries.size }.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ZIcon("M4 6 H20 M7 12 H17 M10 18 H14", 14.dp, stroke = ZunoColors.textPrimary, strokeWidth = 2.4f)
                    Text(ShapeSort.entries[sort].label, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ZunoColors.textPrimary)
                }
                HeaderLink("Shapedex", onShapedex)
                HeaderLink("Recycle", onRecycle, Color(0xFF2A0F33), Color(0x80F0ABFC), Color(0xFFF5D0FE))
            }
            Row(Modifier.offset(24.dp, 62.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip("All", el < 0) { el = -1 }
                Element.entries.forEach { e -> FilterChip(e.label, el == e.ordinal) { el = e.ordinal } }
                FilterChip("In team", teamOnly) { teamOnly = !teamOnly }
            }
            if (list.isEmpty()) {
                Column(Modifier.align(Alignment.TopCenter).padding(top = 150.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("No Shapes match these filters.", fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSecondary)
                    ZButton("Clear filters", { el = -1; teamOnly = false; q = "" }, kind = ButtonKind.Secondary, height = 40.dp, radius = 12.dp, fontSize = 13.sp)
                }
            } else {
                LazyVerticalGrid(
                    GridCells.Adaptive(84.dp), Modifier.padding(start = 24.dp, end = 18.dp, top = 102.dp).fillMaxSize(),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 8.dp, end = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(list, key = { it.id }) { sh -> ShapeCardSmall(sh, inTeam = sh.id in s.team, canUp = canLevel(sh, s, b), power = sh.power(b)) { onShape(sh.id) } }
                }
            }
        }
    }
}

@Composable
fun ShapeCardSmall(sh: OwnedShape, inTeam: Boolean, canUp: Boolean, power: Long, selected: Boolean = false, dim: Boolean = false, sub: String? = null, subColor: Color = ZunoColors.textSecondary, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val g = sh.genome
    Box(Modifier.height(112.dp)) {
        Column(
            Modifier.fillMaxSize().clip(shape)
                .background(if (selected) Brush.verticalGradient(listOf(Color(0xFF3A1446), Color(0xFF3A1446))) else Brush.verticalGradient(listOf(ZunoColors.surfaceRaised2, ZunoColors.surfaceRaised)))
                .border(2.dp, if (selected) Color(0xFFE879F9) else g.rarity.frame(), shape)
                .let { if (dim) it.background(Color(0x730B1020)) else it }
                .pressable(label = "${g.rarity.label} ${g.element.label} ${g.shapeClass.label}, level ${sh.level}, power $power" + (if (inTeam) ", in team" else "") + (if (sh.isNew) ", new" else "")) { onClick() }
                .padding(top = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ShapeFighter(g, 62.dp, skin = sh.skin, showShadow = false)
            Text("Lv ${Num.compact(sh.level.toLong())}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (dim) ZunoColors.textSecondary else ZunoColors.textPrimary)
            Text(sub ?: Num.compact(power), fontFamily = Rubik, fontSize = 11.sp, color = subColor, maxLines = 1)
        }
        if (dim) Box(Modifier.fillMaxSize().clip(shape).background(Color(0x8C0B1020)))
        if (sh.isNew) Box(Modifier.align(Alignment.TopEnd).offset(4.dp, (-6).dp).clip(RoundedCornerShape(6.dp)).background(ZunoColors.feedbackAlert).padding(horizontal = 5.dp, vertical = 1.dp)) {
            Text("NEW", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.sp, color = Color.White)
        }
        if (inTeam) Box(Modifier.padding(4.dp).size(18.dp).clip(RoundedCornerShape(999.dp)).background(ZunoColors.brandCyan), contentAlignment = Alignment.Center) {
            ZIcon(IconPaths.CHECK, 11.dp, stroke = ZunoColors.surfaceBase, strokeWidth = 3.4f)
        }
        if (canUp && !sh.isNew) Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(18.dp).clip(RoundedCornerShape(999.dp)).background(ZunoColors.feedbackSuccess), contentAlignment = Alignment.Center) {
            ZIcon("M12 19 V5 M6 11 L12 5 L18 11", 11.dp, stroke = ZunoColors.surfaceBase, strokeWidth = 3.4f)
        }
    }
}

/** Star display: filled of 5, or "★ N" past five (S43 note). */
@Composable
fun StarsDisplay(stars: Int, size: Dp = 16.dp) {
    if (stars <= 5) Row(horizontalArrangement = Arrangement.spacedBy(1.dp), modifier = Modifier.semantics { contentDescription = "$stars of 5 stars" }) {
        repeat(5) { i -> ZIcon(IconPaths.STAR, size, fill = if (i < stars) ZunoColors.feedbackReward else Color.White.copy(alpha = 0.16f)) }
    } else Row(
        Modifier.clip(RoundedCornerShape(999.dp)).background(Color(0xFF2A1F05)).border(1.dp, ZunoColors.feedbackReward, RoundedCornerShape(999.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ZIcon(IconPaths.STAR, size * 0.8f, fill = ZunoColors.feedbackReward)
        Text("$stars", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.feedbackReward)
    }
}

interface ShapeNav { fun back(); fun levelUp(id: Long); fun ascend(id: Long); fun skills(id: Long, slot: Int); fun skins(id: Long); fun compare(a: Long, b: Long); fun recycle(); fun open(id: Long) }

/** S41 · Shape detail. */
@Composable
fun ShapeDetailScreen(id: Long, nav: ShapeNav) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val toast = LocalToaster.current
    val scope = rememberCoroutineScope()
    val sh = s.shape(id) ?: run { LaunchedEffect(Unit) { nav.back() }; return }
    val g = sh.genome
    val ordered = remember(s.shapes) { sortShapes(s.shapes, ShapeSort.Power, b) }
    val pos = ordered.indexOfFirst { it.id == id }
    var cheer by remember { mutableIntStateOf(0) }
    LaunchedEffect(cheer) { if (cheer > 0) delay(1200) }
    LaunchedEffect(id) { if (sh.isNew) app.store.update { ShapeOps.markSeen(it, id) } }
    val stats = sh.stats(b)
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(160f, 200f, 260f, 240f, g.element.color().copy(alpha = 0.25f)))) {
        DesignStage {
            Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 10.dp).fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                com.zunogen.shapelegends.ui.components.BackButton(nav::back, "Back to collection")
                Text("${pos + 1} OF ${ordered.size}", Modifier.padding(start = 4.dp).weight(1f), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 2.sp, color = ZunoColors.textSecondary)
                IconSquare(IconPaths.BACK, "Previous Shape", { ordered.getOrNull((pos - 1 + ordered.size) % ordered.size)?.let { nav.open(it.id) } }, strokeWidth = 2f)
                IconSquare(IconPaths.NEXT, "Next Shape", { ordered.getOrNull((pos + 1) % ordered.size)?.let { nav.open(it.id) } }, strokeWidth = 2f)
                IconSquare(
                    if (sh.locked) "M7 11 H17 V21 H7 Z M9 11 V8 A3 3 0 0 1 15 8 V11" else "M7 11 H17 V21 H7 Z M9 11 V8 A3 3 0 0 1 15 8",
                    if (sh.locked) "Unlock Shape" else "Lock Shape so it cannot be recycled",
                    {
                        scope.launch { app.store.update { ShapeOps.toggleLock(it, id) } }
                        toast.show(if (sh.locked) "Unlocked. It can be recycled or fused again." else "Locked. It can't be recycled or fused.")
                    },
                    stroke = if (sh.locked) ZunoColors.feedbackReward else ZunoColors.textPrimary, strokeWidth = 2f,
                    background = if (sh.locked) Color(0xFF2A1F05) else Color(0xD9121933), border = if (sh.locked) ZunoColors.feedbackReward else Color.White.copy(alpha = 0.14f),
                )
                IconSquare(IconPaths.PERSON, "Set as profile avatar", {
                    scope.launch { app.store.update { ShapeOps.setAvatar(it, id) } }
                    toast.show("Set as your profile avatar.")
                }, strokeWidth = 2f, stroke = if (s.profile.avatarShapeId == id) ZunoColors.brandMint else ZunoColors.textPrimary)
                IconSquare(IconPaths.TRASH, "Recycle this Shape", nav::recycle, stroke = Color(0xFFF5D0FE), strokeWidth = 2f, background = Color(0xFF2A0F33), border = Color(0x80F0ABFC))
            }
            Box(Modifier.offset(70.dp, 60.dp).width(180.dp).pressable(label = "Tap to play the victory pose", cue = { it.tap() }) {
                cheer++; app.audio.play(com.zunogen.shapelegends.audio.Cue.RewardPop)
            }) {
                val victory = cheerActive(cheer)
                ShapeFighterCard(g, 180.dp, animate = true, skin = sh.skin, pose = if (victory) Pose.Victory else Pose.Idle)
            }
            Column(Modifier.align(Alignment.TopEnd).offset((-24).dp, 62.dp).width(460.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Tag(g.element.label, g.element.color(), height = 26.dp)
                    Tag(g.shapeClass.label, ZunoColors.surfaceRaised2, ZunoColors.textPrimary, height = 26.dp, border = Color.White.copy(alpha = 0.16f), weight = FontWeight.SemiBold)
                    Tag(g.rarity.label, Color(0xFF1E1436), g.rarity.text(), height = 26.dp, border = g.rarity.frame())
                    StarsDisplay(sh.stars)
                    Text("Lv ${Num.compact(sh.level.toLong())} / ${Num.compact(sh.levelCap(b).toLong())}", Modifier.padding(start = 4.dp), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.brandMint)
                    Box(Modifier.weight(1f))
                    ZIcon(IconPaths.BOLT, 14.dp, fill = ZunoColors.feedbackReward)
                    Text(Num.compact(sh.power(b)), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ZunoColors.feedbackRewardSoft)
                }
                val statList = listOf(
                    "HP" to Num.compact(stats.hp), "ATK" to Num.compact(stats.atk), "DEF" to Num.compact(stats.def),
                    "SPD" to "${stats.spd}", "CRIT" to "${Math.round(stats.crit * 100)}%", "Energy" to String.format(java.util.Locale.US, "%.2f×", stats.energyRegen),
                )
                for (row in statList.chunked(3)) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { (k, v) ->
                        Row(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(10.dp)).background(ZunoColors.surfaceRaised).border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(k, Modifier.weight(1f), fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                            Text(v, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ZunoColors.textPrimary)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    sh.skills.all.forEachIndexed { i, sk ->
                        val ult = i == 2
                        val color = if (ult) ZunoColors.brandEnergy else if (i == 3) ZunoColors.feedbackReward else g.element.color()
                        Column(
                            Modifier.weight(1f).height(62.dp).clip(RoundedCornerShape(12.dp)).background(ZunoColors.surfaceRaised)
                                .border(1.dp, if (ult) Color(0x6622D3EE) else Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                                .pressable(label = "${sk.slot.label}, ${sk.name}, level ${sh.skillLevels.getOrElse(i) { 1 }}") { nav.skills(id, i) }.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                ZIcon(SkillTexts.icon(sk), 20.dp, fill = color)
                                Box(Modifier.weight(1f))
                                Text("Lv ${sh.skillLevels.getOrElse(i) { 1 }}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = ZunoColors.textSecondary)
                            }
                            Text(sk.name, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(sk.slot.label, fontFamily = Rubik, fontSize = 11.sp, color = ZunoColors.textSecondary)
                        }
                    }
                }
                Text(Lore.of(g), fontFamily = Rubik, fontStyle = FontStyle.Italic, fontSize = 12.sp, color = ZunoColors.textSoft)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ZButton("Level up", { nav.levelUp(id) }, Modifier.weight(1.3f), fontSize = 14.sp, glow = false, leading = { ZIcon("M12 19 V5 M6 11 L12 5 L18 11", 14.dp, stroke = Color.White, strokeWidth = 3f) })
                    DetailButton("Ascend", Color(0xFF2A1F05), Color(0x99FFC83D), ZunoColors.feedbackRewardSoft) { nav.ascend(id) }
                    DetailButton("Skins", ZunoColors.surfaceRaised2, Color.White.copy(alpha = 0.16f), ZunoColors.textPrimary) { nav.skins(id) }
                    DetailButton("Compare", ZunoColors.surfaceRaised2, Color.White.copy(alpha = 0.16f), ZunoColors.textPrimary) {
                        val other = ordered.firstOrNull { it.id != id }
                        if (other != null) nav.compare(id, other.id) else toast.show("You need a second Shape to compare.")
                    }
                }
            }
        }
    }
}

@Composable
private fun cheerActive(cheer: Int): Boolean {
    var on by remember { mutableStateOf(false) }
    LaunchedEffect(cheer) { if (cheer > 0) { on = true; delay(1200); on = false } }
    return on
}

@Composable
private fun RowScope.DetailButton(label: String, bg: Color, border: Color, fg: Color, onClick: () -> Unit) {
    val r = RoundedCornerShape(14.dp)
    Box(Modifier.weight(1f).height(44.dp).clip(r).background(bg).border(1.dp, border, r).pressable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = fg)
    }
}

