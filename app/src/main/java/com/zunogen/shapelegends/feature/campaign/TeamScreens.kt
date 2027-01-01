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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.LocalApp
import com.zunogen.shapelegends.battle.BattlePlans
import com.zunogen.shapelegends.battle.Modes
import com.zunogen.shapelegends.feature.common.DesignStage
import com.zunogen.shapelegends.feature.common.Derived
import com.zunogen.shapelegends.feature.common.saveState
import com.zunogen.shapelegends.game.content.StageGenerator
import com.zunogen.shapelegends.game.model.Element
import com.zunogen.shapelegends.game.model.Pose
import com.zunogen.shapelegends.game.save.GameLogic
import com.zunogen.shapelegends.game.util.Num
import com.zunogen.shapelegends.ui.components.ButtonKind
import com.zunogen.shapelegends.ui.components.Glow
import com.zunogen.shapelegends.ui.components.IconPaths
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
import com.zunogen.shapelegends.ui.theme.color
import com.zunogen.shapelegends.ui.theme.frame
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Enemy elements and recommended power for the fight a team is being picked for. */
class FightInfo(val title: String, val enemies: List<Element>, val recommended: Long)

fun fightInfo(app: com.zunogen.shapelegends.AppContainer, s: com.zunogen.shapelegends.game.save.SaveState, mode: String, key: String): FightInfo? = when (mode) {
    Modes.CAMPAIGN -> StageGenerator.generate(key.toLong(), s.installSalt, app.balance).let { FightInfo("STAGE ${it.label}", it.enemies.map { e -> e.genome.element }, it.targetPower) }
    Modes.TOWER, Modes.ARENA, Modes.CHALLENGE -> runCatching { com.zunogen.shapelegends.battle.BattlePlans.build(app, s, mode, key, 0) }.getOrNull()?.let { p ->
        FightInfo(p.title.uppercase(), p.setup.enemy.map { it.genome.element }, p.setup.enemy.sumOf { e -> com.zunogen.shapelegends.game.model.Formulas.stats(e.genome, e.level, e.stars, app.balance, e.statBoost).power(app.balance) })
    }
    else -> null
}

/** S23 · Choose team: three slots, element filter, roster, power and matchups, presets, auto-pick. */
@Composable
fun TeamScreen(mode: String, key: String, onBack: () -> Unit, onStart: (() -> Unit)?) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val toast = LocalToaster.current
    val scope = rememberCoroutineScope()
    val info = remember(mode, key, s.installSalt) { fightInfo(app, s, mode, key) }
    var slots by rememberSaveable { mutableStateOf(listOf(s.team.getOrElse(0) { -1L }, s.team.getOrElse(1) { -1L }, s.team.getOrElse(2) { -1L })) }
    var filter by rememberSaveable { mutableIntStateOf(-1) }
    var preset by rememberSaveable { mutableIntStateOf(-1) }
    fun commit(next: List<Long>) {
        slots = next
        val ids = next.filter { it >= 0 }
        if (ids.isNotEmpty()) scope.launch { app.store.update { GameLogic.setTeam(it, ids, preset) } }
    }
    // "Auto-pick team before battles": fill the best team for this fight once on arrival.
    val autoPick = com.zunogen.shapelegends.feature.common.settingsState().value.autoTeam
    var autoDone by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (autoPick && onStart != null && !autoDone) {
            autoDone = true
            val ids = GameLogic.autoTeam(s, info?.enemies.orEmpty(), b)
            if (ids.isNotEmpty()) commit(List(3) { i -> ids.getOrElse(i) { -1L } })
        }
    }
    val chosen = slots.mapNotNull { id -> s.shape(id) }
    val power = chosen.sumOf { it.power(b) }
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(270f, 130f, 420f, 200f, Color(0xFF1E1A52)))) {
        DesignStage {
            ScreenHeader("Choose team", onBack, if (onStart != null) "Back to stage" else "Back", overline = info?.title ?: "YOUR TEAM", top = 10.dp)
            // Slots.
            Row(Modifier.offset(24.dp, 62.dp).width(500.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (k in 0..2) {
                    val sh = s.shape(slots[k])
                    val shape = RoundedCornerShape(16.dp)
                    Box(
                        Modifier.weight(1f).height(140.dp).clip(shape)
                            .background(if (sh != null) Brush.verticalGradient(listOf(ZunoColors.surfaceRaised2, ZunoColors.surfaceRaised)) else Brush.verticalGradient(listOf(Color(0x80121933), Color(0x80121933))))
                            .border(2.dp, sh?.genome?.rarity?.frame() ?: Color.White.copy(alpha = 0.2f), shape)
                            .pressable(label = if (sh != null) "Remove ${sh.genome.element.label} ${sh.genome.shapeClass.label} from slot ${k + 1}" else "Empty slot ${k + 1}") {
                                if (sh != null) {
                                    val next = slots.toMutableList().also { it[k] = -1 }
                                    if (next.all { it < 0 }) toast.show("Your team needs at least one Shape.") else commit(next)
                                } else toast.show("Tap a Shape below to fill this slot.")
                            },
                    ) {
                        Text(if (k == 0) "LEAD" else "SLOT ${k + 1}", Modifier.padding(start = 8.dp, top = 6.dp), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = ZunoColors.textSecondary)
                        if (sh != null) {
                            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
                                ShapeFighter(sh.genome, 84.dp, skin = sh.skin, showShadow = false)
                                Text("Lv ${sh.level} · ${Num.compact(sh.power(b))}", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = ZunoColors.textPrimary)
                            }
                            Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).clip(RoundedCornerShape(999.dp)).background(Color(0xCC0B1020)), contentAlignment = Alignment.Center) {
                                ZIcon(IconPaths.CLOSE, 12.dp, stroke = ZunoColors.textPrimary, strokeWidth = 3f)
                            }
                        } else {
                            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
                                ZIcon(IconPaths.PLUS, 28.dp, stroke = ZunoColors.textLabel)
                                Text("Tap a Shape below", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                            }
                        }
                    }
                }
            }
            // Element filter.
            Row(Modifier.offset(24.dp, 210.dp).width(500.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (listOf(-1) + Element.entries.map { it.ordinal }).forEach { e ->
                    val on = filter == e
                    val chip = RoundedCornerShape(999.dp)
                    Box(
                        Modifier.height(28.dp).clip(chip).background(if (on) Color(0xFF2E2A7A) else ZunoColors.surfaceBase).border(1.dp, if (on) Color(0xFF8B5CF6) else Color.White.copy(alpha = 0.16f), chip)
                            .pressable(role = Role.Tab) { filter = e }.padding(horizontal = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(if (e < 0) "All" else Element.entries[e].label, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = if (on) Color.White else ZunoColors.textSoft) }
                }
            }
            // Roster.
            val roster = s.shapes.filter { filter < 0 || it.genome.element.ordinal == filter }.sortedByDescending { it.power(b) }
            if (roster.isEmpty()) {
                Box(Modifier.offset(24.dp, 244.dp).width(500.dp).height(102.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                    Text("No Shapes of this element yet. Forge one in the Shape Lab.", fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSecondary)
                }
            } else {
                LazyRow(Modifier.offset(24.dp, 244.dp).width(500.dp).height(110.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(roster, key = { it.id }) { sh ->
                        val inTeam = sh.id in slots
                        val shape = RoundedCornerShape(14.dp)
                        Box(
                            Modifier.width(84.dp).height(102.dp).graphicsLayer { alpha = if (inTeam) 0.7f else 1f }.clip(shape).background(ZunoColors.surfaceRaised)
                                .border(2.dp, if (inTeam) ZunoColors.brandCyan else sh.genome.rarity.frame(), shape)
                                .pressable(label = "${sh.genome.rarity.label} ${sh.genome.element.label} ${sh.genome.shapeClass.label}, level ${sh.level}" + if (inTeam) ", in team, tap to remove" else ", tap to add") {
                                    val at = slots.indexOf(sh.id)
                                    if (at >= 0) {
                                        val next = slots.toMutableList().also { it[at] = -1 }
                                        if (next.all { it < 0 }) toast.show("Your team needs at least one Shape.") else commit(next)
                                        return@pressable
                                    }
                                    val free = slots.indexOf(-1L)
                                    if (free < 0) toast.show("Team is full. Tap a slot above to free it first.")
                                    else commit(slots.toMutableList().also { it[free] = sh.id })
                                },
                        ) {
                            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                                ShapeFighter(sh.genome, 60.dp, skin = sh.skin, showShadow = false)
                                Text("Lv ${sh.level}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.textPrimary)
                                Text(Num.compact(sh.power(b)), fontFamily = Rubik, fontSize = 11.sp, color = ZunoColors.textSecondary)
                            }
                            if (inTeam) Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(18.dp).clip(RoundedCornerShape(999.dp)).background(ZunoColors.brandCyan), contentAlignment = Alignment.Center) {
                                ZIcon(IconPaths.CHECK, 11.dp, stroke = ZunoColors.surfaceBase, strokeWidth = 3.4f)
                            }
                        }
                    }
                }
            }
            // Summary.
            val panel = RoundedCornerShape(16.dp)
            Column(
                Modifier.align(Alignment.TopEnd).offset((-24).dp, 62.dp).width(236.dp).height(182.dp).clip(panel).background(Color(0xE6121933)).border(1.dp, Color.White.copy(alpha = 0.08f), panel)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                SectionLabel("TEAM POWER")
                Text(Num.full(power), style = TextStyle(fontFamily = RussoOne, fontSize = 30.sp, lineHeight = 34.sp, color = ZunoColors.textPrimary))
                if (info != null) {
                    val ok = power >= info.recommended
                    Text("${if (ok) "Above" else "Below"} recommended ${Num.compact(info.recommended)}", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = if (ok) ZunoColors.feedbackSuccessSoft else ZunoColors.feedbackDangerSoft)
                    SectionLabel("VS ENEMY", Modifier.padding(top = 6.dp))
                    chosen.forEach { sh ->
                        val el = sh.genome.element
                        val target = info.enemies.firstOrNull { el.beats(it) }
                        val weak = info.enemies.firstOrNull { it.beats(el) }
                        Row(Modifier.fillMaxWidth().height(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(10.dp).clip(RoundedCornerShape(999.dp)).background(el.color()))
                            Text(if (target != null) "${el.label} › ${target.label}" else if (weak != null) "${el.label} vs ${weak.label}" else el.label, fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textPrimary)
                            Box(Modifier.weight(1f))
                            Text(if (target != null) "+30%" else if (weak != null) "−20%" else "even", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                                color = if (target != null) ZunoColors.feedbackSuccessSoft else if (weak != null) ZunoColors.feedbackDangerSoft else ZunoColors.textSecondary)
                        }
                    }
                }
            }
            // Presets and auto-pick.
            Row(Modifier.align(Alignment.TopEnd).offset((-24).dp, 252.dp).width(236.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (k in 0..2) {
                    val on = preset == k
                    val p = s.presets.getOrNull(k)
                    val r = RoundedCornerShape(10.dp)
                    Box(
                        Modifier.width(44.dp).height(40.dp).clip(r).background(if (on) Color(0xFF2E2A7A) else ZunoColors.surfaceRaised).border(1.dp, if (on) Color(0xFF8B5CF6) else Color.White.copy(alpha = 0.16f), r)
                            .pressable(label = "Load team preset ${k + 1}") {
                                preset = k
                                val ids = p?.ids?.filter { id -> s.shape(id) != null }.orEmpty()
                                if (ids.isEmpty()) toast.show("Preset ${k + 1} is empty. Build a team and it saves here.")
                                else commit(List(3) { i -> ids.getOrElse(i) { -1L } })
                            },
                        contentAlignment = Alignment.Center,
                    ) { Text("${k + 1}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.textPrimary) }
                }
                val r = RoundedCornerShape(10.dp)
                Box(
                    Modifier.weight(1f).height(40.dp).clip(r).background(Color(0xFF0E2A33)).border(1.dp, Color(0x805EEAD4), r).pressable {
                        val ids = GameLogic.autoTeam(s, info?.enemies.orEmpty(), b)
                        commit(List(3) { i -> ids.getOrElse(i) { -1L } })
                        toast.show(if (info != null) "Picked your strongest team for this fight." else "Picked your strongest team.")
                    },
                    contentAlignment = Alignment.Center,
                ) { Text("Auto-pick", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.brandMint) }
            }
            ZButton(
                if (onStart != null) "START" else "DONE", { if (onStart != null) onStart() else onBack() },
                Modifier.align(Alignment.TopEnd).offset((-24).dp, 300.dp).width(236.dp), height = 48.dp, fontSize = 20.sp, display = true,
                enabled = chosen.isNotEmpty(), onDisabledClick = { toast.show("Add at least one Shape to your team.") },
            )
        }
    }
}

/** S24 · Versus: teams face off while the battle loads; tap to fight. */
@Composable
fun VersusScreen(mode: String, key: String, onFight: () -> Unit) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val reduce = LocalReduceMotion.current
    val plan = remember(mode, key) { runCatching { BattlePlans.build(app, s, mode, key, 0) }.getOrNull() } ?: return
    var pct by remember { mutableFloatStateOf(if (reduce) 100f else 20f) }
    val slam = remember { Animatable(if (reduce) 1f else 1.8f) }
    LaunchedEffect(Unit) {
        launch { slam.animateTo(1f, tween(400, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))) }
        while (pct < 100f) { delay(120); pct = minOf(100f, pct + 10f) }
    }
    val ready = pct >= 100f
    val mine = plan.setup.player
    val theirs = plan.setup.enemy
    val myPower = s.teamPower(b)
    val enemyPower = plan.stage?.targetPower ?: 0
    Box(
        Modifier.fillMaxSize().background(ZunoColors.surfaceBase)
            .pressable(label = "${plan.title}, your team versus the enemy team. Tap to fight", cue = { it.confirm() }) { if (ready) onFight() },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            val mid = w * 450f / 800f; val off = w * 100f / 800f
            drawPath(Path().apply { moveTo(0f, 0f); lineTo(mid, 0f); lineTo(mid - off, h); lineTo(0f, h); close() }, Brush.linearGradient(listOf(Color(0xFF3B1A8C), Color(0xFF1E1A52)), Offset.Zero, Offset(mid, h)))
            drawPath(Path().apply { moveTo(mid, 0f); lineTo(w, 0f); lineTo(w, h); lineTo(mid - off, h); close() }, Brush.linearGradient(listOf(Color(0xFF7A1E10), Color(0xFF2A0D1C)), Offset(w, 0f), Offset(mid - off, h)))
            drawPath(Path().apply { moveTo(mid - 4, 0f); lineTo(mid + 4, 0f); lineTo(mid - off + 4, h); lineTo(mid - off - 4, h); close() }, ZunoColors.feedbackReward)
        }
        DesignStage {
            mine.getOrNull(1)?.let { ShapeFighter(it.genome, 100.dp, Modifier.offset(20.dp, 96.dp).graphicsLayer { alpha = 0.85f }, skin = it.skin) }
            mine.getOrNull(2)?.let { ShapeFighter(it.genome, 100.dp, Modifier.offset(196.dp, 96.dp).graphicsLayer { alpha = 0.85f }, skin = it.skin) }
            mine.firstOrNull()?.let { ShapeFighter(it.genome, 160.dp, Modifier.offset(82.dp, 126.dp), pose = Pose.Attack, skin = it.skin) }
            theirs.getOrNull(2)?.let { ShapeFighter(it.genome, 100.dp, Modifier.align(Alignment.TopEnd).offset((-20).dp, 96.dp).graphicsLayer { alpha = 0.85f }, flip = true) }
            theirs.getOrNull(1)?.let { ShapeFighter(it.genome, 100.dp, Modifier.align(Alignment.TopEnd).offset((-196).dp, 96.dp).graphicsLayer { alpha = 0.85f }, flip = true) }
            theirs.firstOrNull()?.let { ShapeFighter(it.genome, 160.dp, Modifier.align(Alignment.TopEnd).offset((-82).dp, 126.dp), pose = Pose.Attack, flip = true) }
            Column(Modifier.offset(24.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("${s.profile.name.uppercase()} · TEAM POWER ${Num.full(myPower)}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 2.sp, color = ZunoColors.brandLilac)
                mine.firstOrNull()?.let { Text(it.genome.name, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, color = ZunoColors.textPrimary) }
            }
            Column(Modifier.align(Alignment.TopEnd).offset((-24).dp, 16.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("ENEMY · POWER ${Num.full(enemyPower)}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 2.sp, color = Color(0xFFFFB48F))
                theirs.firstOrNull()?.let { Text(it.genome.name, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, color = ZunoColors.textPrimary) }
            }
            Text(
                "VS", Modifier.align(Alignment.TopCenter).offset(y = 120.dp).graphicsLayer { scaleX = slam.value; scaleY = slam.value },
                style = TextStyle(fontFamily = RussoOne, fontSize = 72.sp, lineHeight = 80.sp, color = Color.White, shadow = Shadow(Color(0xFF7A4E00), Offset(0f, 8f), 0f)),
            )
            val bar = RoundedCornerShape(14.dp)
            Row(
                Modifier.align(Alignment.BottomCenter).padding(start = 24.dp, end = 24.dp, bottom = 14.dp).fillMaxWidth().height(44.dp).clip(bar).background(Color(0xCC0B1020)).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("${plan.title} · ${plan.subtitle}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.textPrimary, maxLines = 1)
                val tip = plan.modifiers.firstOrNull()?.let { "Tip: ${it.text}" } ?: bestCounter(theirs.map { it.genome.element })?.let { (e, t) -> "Tip: ${e.label} hits ${t.label} for +30% damage." } ?: "Tip: tap Attack again and again for a 4-hit combo."
                Text(tip, Modifier.weight(1f), fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSoft, maxLines = 1)
                com.zunogen.shapelegends.ui.components.Bar(pct / 100f, Modifier.width(120.dp), height = 8.dp, label = "Loading battle")
                Text(if (ready) "Tap to fight" else "Loading ${pct.toInt()}%", Modifier.width(92.dp), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (ready) ZunoColors.brandMint else ZunoColors.textSecondary)
            }
        }
    }
}

