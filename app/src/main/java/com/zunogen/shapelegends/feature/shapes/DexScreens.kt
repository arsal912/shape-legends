package com.zunogen.shapelegends.feature.shapes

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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.LocalApp
import com.zunogen.shapelegends.feature.common.DesignStage
import com.zunogen.shapelegends.feature.common.saveState
import com.zunogen.shapelegends.game.model.Element
import com.zunogen.shapelegends.game.model.Formulas
import com.zunogen.shapelegends.game.model.Rarity
import com.zunogen.shapelegends.game.procgen.ShapeData
import com.zunogen.shapelegends.game.save.ShapeOps
import com.zunogen.shapelegends.game.util.Num
import com.zunogen.shapelegends.ui.components.ButtonKind
import com.zunogen.shapelegends.ui.components.Currency
import com.zunogen.shapelegends.ui.components.CurrencyIcon
import com.zunogen.shapelegends.ui.components.CurrencyPill
import com.zunogen.shapelegends.ui.components.Glow
import com.zunogen.shapelegends.ui.components.LocalFeedback
import com.zunogen.shapelegends.ui.components.LocalToaster
import com.zunogen.shapelegends.ui.components.ScreenHeader
import com.zunogen.shapelegends.ui.components.ZButton
import com.zunogen.shapelegends.ui.components.ZDialog
import com.zunogen.shapelegends.ui.components.pressable
import com.zunogen.shapelegends.ui.components.screenBackground
import com.zunogen.shapelegends.ui.fighter.PathCache
import com.zunogen.shapelegends.ui.fighter.ShapeFighter
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoColors
import com.zunogen.shapelegends.ui.theme.color
import com.zunogen.shapelegends.ui.theme.frame
import com.zunogen.shapelegends.ui.theme.tint
import kotlinx.coroutines.launch

/** S46 · Shapedex: every body shape in every element, lit up once discovered. */
@Composable
fun ShapedexScreen(onBack: () -> Unit) {
    val s = saveState() ?: return
    val toast = LocalToaster.current
    val bodies = ShapeData.BODIES.values.flatten()
    val total = bodies.size * Element.entries.size
    val found = s.discovered.size
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(400f, 180f, 420f, 220f, Color(0xFF161D42)))) {
        DesignStage {
            ScreenHeader("Shapedex", onBack, "Back to collection", top = 10.dp) {
                Text("$found / $total found", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ZunoColors.textSoft)
            }
            Column(Modifier.offset(24.dp, 62.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(Modifier.padding(start = 80.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    ShapeData.BODIES.keys.forEach { cls ->
                        Box(Modifier.width((34 * 4 + 3 * 3).dp).padding(end = 8.dp), contentAlignment = Alignment.Center) {
                            Text(cls.uppercase(), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp, color = ZunoColors.textLabel)
                        }
                    }
                }
                Element.entries.forEach { e ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(Modifier.width(77.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(10.dp).clip(RoundedCornerShape(999.dp)).background(e.color()))
                            Text(e.label, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = ZunoColors.textPrimary)
                        }
                        bodies.forEachIndexed { i, body ->
                            val have = "$body:${e.label}" in s.discovered
                            val r = RoundedCornerShape(9.dp)
                            Box(
                                Modifier.padding(end = if (i % 4 == 3 && i < bodies.lastIndex) 8.dp else 0.dp).size(34.dp).clip(r)
                                    .background(if (have) e.color().copy(alpha = 0.18f) else ZunoColors.surfaceSunken)
                                    .border(1.dp, if (have) e.color().copy(alpha = 0.6f) else Color.White.copy(alpha = 0.08f), r)
                                    .pressable(label = "${e.label} ${body}, " + if (have) "discovered" else "not found yet") {
                                        toast.show(if (have) "${e.label} ${body.replaceFirstChar { it.uppercase() }}: discovered." else "Not found yet. Forge or fuse a ${e.label} ${body} Shape to fill this in.")
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Canvas(Modifier.size(24.dp)) {
                                    val k = size.width / 110f
                                    scale(k, k, Offset.Zero) {
                                        drawContext.transform.translate(55f, 55f)
                                        val p = PathCache.get(ShapeData.BODY.getValue(body).d)
                                        if (have) { drawPath(p, e.color()); drawPath(p, e.tint(), style = Stroke(5f)) } else drawPath(p, Color.White.copy(alpha = 0.1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            val parts = listOf(
                "Bodies" to "${s.discovered.size}/$total",
                "Eyes" to "${s.shapes.map { it.genome.eyes }.distinct().size}/${ShapeData.EYES.size}",
                "Mouths" to "${s.shapes.map { it.genome.mouth }.distinct().size}/${ShapeData.MOUTHS.size}",
                "Heads" to "${s.shapes.map { it.genome.head }.distinct().size}/${ShapeData.HEADS.size}",
                "Backs" to "${s.shapes.map { it.genome.back }.filter { it >= 0 }.distinct().size}/${ShapeData.BACKS.size}",
                "Weapons" to "${s.shapes.mapNotNull { it.genome.weapon }.distinct().size}/${ShapeData.WEAPONS.size}",
            )
            Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 310.dp).fillMaxWidth().height(38.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xE6121933)).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                parts.forEach { (k, v) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(k, fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                        Text(v, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.textPrimary)
                    }
                }
            }
        }
    }
}

/** S47 · Compare two Shapes stat by stat. */
@Composable
fun CompareScreen(aId: Long, bId0: Long, onBack: () -> Unit, onTeam: () -> Unit) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val a = s.shape(aId) ?: return
    val picks = remember(s.shapes) { sortShapes(s.shapes.filter { it.id != aId }, ShapeSort.Power, b).take(3) }
    var bId by rememberSaveable { mutableLongStateOf(bId0) }
    val other = s.shape(bId) ?: picks.firstOrNull() ?: return
    val sa = a.stats(b); val sb = other.stats(b)
    val rows = listOf(
        Triple("HP", sa.hp.toDouble(), sb.hp.toDouble()), Triple("ATK", sa.atk.toDouble(), sb.atk.toDouble()), Triple("DEF", sa.def.toDouble(), sb.def.toDouble()),
        Triple("SPD", sa.spd.toDouble(), sb.spd.toDouble()), Triple("CRIT", sa.crit * 100, sb.crit * 100), Triple("Power", a.power(b).toDouble(), other.power(b).toDouble()),
    )
    val aWins = rows.count { it.second > it.third }; val bWins = rows.count { it.third > it.second }
    Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to a.genome.element.color().copy(alpha = 0.25f).compositeDark(), 0.4f to ZunoColors.surfaceBase, 0.6f to ZunoColors.surfaceBase, 1f to other.genome.element.color().copy(alpha = 0.25f).compositeDark()))) {
        DesignStage {
            ScreenHeader("Compare", onBack, "Back to Shape", top = 10.dp)
            Column(Modifier.offset(24.dp, 62.dp).width(180.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ShapeFighter(a.genome, 130.dp, skin = a.skin)
                Text(a.genome.name, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, color = ZunoColors.textPrimary)
                Text("Lv ${a.level} · ${a.genome.rarity.label}", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
            }
            Column(Modifier.align(Alignment.TopEnd).offset((-24).dp, 62.dp).width(180.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ShapeFighter(other.genome, 130.dp, flip = true, skin = other.skin)
                Text(other.genome.name, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, color = ZunoColors.textPrimary)
                Text("Lv ${other.level} · ${other.genome.rarity.label}", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
            }
            Column(Modifier.align(Alignment.TopCenter).offset(y = 66.dp).width(368.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.forEach { (k, x, y) ->
                    val max = maxOf(x, y).coerceAtLeast(1e-9)
                    fun fmt(v: Double) = if (k == "CRIT") "${Math.round(v)}%" else Num.compact(v.toLong())
                    Row(Modifier.height(34.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                            Text(fmt(x), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = if (x > y) ZunoColors.feedbackSuccessSoft else ZunoColors.textPrimary)
                            Box(Modifier.width(70.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(ZunoColors.surfaceRaised2), contentAlignment = Alignment.CenterEnd) {
                                Box(Modifier.fillMaxWidth((x / max).toFloat()).height(8.dp).background(if (x >= y) ZunoColors.feedbackSuccess else ZunoColors.textLabel))
                            }
                        }
                        Text(k, Modifier.width(64.dp), fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = ZunoColors.textSecondary, textAlign = TextAlign.Center)
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.width(70.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(ZunoColors.surfaceRaised2)) {
                                Box(Modifier.fillMaxWidth((y / max).toFloat()).height(8.dp).background(if (y >= x) ZunoColors.feedbackSuccess else ZunoColors.textLabel))
                            }
                            Text(fmt(y), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = if (y > x) ZunoColors.feedbackSuccessSoft else ZunoColors.textPrimary)
                        }
                    }
                }
                Text(
                    when { aWins > bWins -> "${a.genome.name} wins $aWins of ${rows.size} stats"; bWins > aWins -> "${other.genome.name} wins $bWins of ${rows.size} stats"; else -> "An even match" },
                    Modifier.fillMaxWidth(), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.brandMint, textAlign = TextAlign.Center,
                )
            }
            ZButton("Edit team", onTeam, Modifier.offset(24.dp, 300.dp).width(180.dp), kind = ButtonKind.Secondary, fontSize = 14.sp)
            Row(Modifier.align(Alignment.TopEnd).offset((-24).dp, 300.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Compare with", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                picks.forEach { p ->
                    val on = p.id == other.id
                    val c = RoundedCornerShape(999.dp)
                    Box(Modifier.size(44.dp).clip(c).background(ZunoColors.surfaceRaised2).border(2.dp, if (on) ZunoColors.brandEnergy else p.genome.rarity.frame(), c)
                        .pressable(role = Role.RadioButton, label = "Compare with ${p.genome.name}") { bId = p.id }, contentAlignment = Alignment.TopCenter) {
                        ShapeFighter(p.genome, 50.dp, Modifier.requiredSize(50.dp, 55.dp), skin = p.skin, showShadow = false)
                    }
                }
            }
        }
    }
}

private fun Color.compositeDark(): Color = Color(red * alpha + 0.043f * (1 - alpha), green * alpha + 0.063f * (1 - alpha), blue * alpha + 0.125f * (1 - alpha), 1f)

/** S48 · Recycle: turn spare Shapes into Essence. Team, avatar and locked Shapes are protected. */
@Composable
fun RecycleScreen(onBack: () -> Unit, preselect: Long = 0) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val b = app.balance
    val toast = LocalToaster.current
    val fx = LocalFeedback.current
    val scope = rememberCoroutineScope()
    var sel by rememberSaveable { mutableStateOf(if (preselect > 0 && s.shape(preselect)?.let { ShapeOps.recyclable(s, it) } == true) listOf(preselect) else emptyList()) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    val list = remember(s.shapes) { sortShapes(s.shapes, ShapeSort.Rarity, b).reversed() }
    val valid = sel.filter { id -> s.shape(id)?.let { ShapeOps.recyclable(s, it) } == true }
    val gain = ShapeOps.recycleValue(s, valid, b)
    val askFirst = com.zunogen.shapelegends.feature.common.settingsState().value.confirmRecycle ||
        valid.any { id -> (s.shape(id)?.genome?.rarity?.ordinal ?: 0) >= Rarity.Legendary.ordinal }
    fun recycleNow() {
        val n = valid.size; val g = gain
        scope.launch { if (applyOp(app) { ShapeOps.recycle(it, valid, b) } == null) { fx.claim(); sel = emptyList(); toast.show("Recycled $n Shape${if (n == 1) "" else "s"} for +${Num.full(g)} Essence.") } }
    }
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(400f, 180f, 420f, 220f, Color(0xFF2A0F33)))) {
        DesignStage {
            ScreenHeader("Recycle", onBack, "Back", top = 10.dp) { CurrencyPill(Currency.Essence, s.wallet.essence, compact = false) }
            LazyVerticalGrid(GridCells.Adaptive(84.dp), Modifier.padding(start = 24.dp, end = 18.dp, top = 62.dp, bottom = 64.dp).fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, end = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list, key = { it.id }) { sh ->
                    val blocked = when { sh.id in s.team -> "In team"; sh.locked -> "Locked"; sh.id == s.profile.avatarShapeId -> "Avatar"; else -> null }
                    val on = sh.id in valid
                    ShapeCardSmall(sh, false, false, sh.power(b), selected = on, dim = blocked != null,
                        sub = blocked ?: "Lv ${sh.level} · +${Formulas.recycleValue(sh.genome.rarity, sh.stars, sh.level, b)}",
                        subColor = if (blocked != null) ZunoColors.feedbackRewardSoft else ZunoColors.textSoft) {
                        when (blocked) {
                            "In team" -> toast.show("Remove it from your team first.")
                            "Locked" -> toast.show("Unlock it on its detail page first.")
                            "Avatar" -> toast.show("This Shape is your profile avatar. Pick another avatar first.")
                            else -> sel = if (on) sel - sh.id else sel + sh.id
                        }
                    }
                }
            }
            Row(Modifier.align(Alignment.BottomCenter).padding(start = 24.dp, end = 24.dp, bottom = 10.dp).fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xE6121933))
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (valid.isEmpty()) "Nothing selected" else "${valid.size} selected", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ZunoColors.textPrimary)
                if (valid.isNotEmpty()) { CurrencyIcon(Currency.Essence, 16.dp); Text("+${Num.full(gain)}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFFF5D0FE)) }
                Box(Modifier.weight(1f))
                ZButton("All Commons", { sel = list.filter { ShapeOps.recyclable(s, it) && it.genome.rarity == Rarity.Common }.map { it.id } }, kind = ButtonKind.Secondary, height = 36.dp, radius = 10.dp, fontSize = 12.sp)
                ZButton("Clear", { sel = emptyList() }, kind = ButtonKind.Secondary, height = 36.dp, radius = 10.dp, fontSize = 12.sp)
                ZButton("Recycle", { if (askFirst) confirm = true else recycleNow() }, height = 36.dp, radius = 10.dp, fontSize = 13.sp, glow = false, enabled = valid.isNotEmpty(), onDisabledClick = { toast.show("Select Shapes to recycle.") })
            }
        }
        if (confirm) ZDialog({ confirm = false }, width = 360.dp) {
            Text("Recycle ${valid.size} Shape${if (valid.size == 1) "" else "s"}?", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ZunoColors.textPrimary)
            Text("They are gone for good. You get ${Num.full(gain)} Essence.", fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSoft)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ZButton("Cancel", { confirm = false }, Modifier.weight(1f), kind = ButtonKind.Secondary, fontSize = 14.sp)
                ZButton("Recycle", {
                    confirm = false
                    recycleNow()
                }, Modifier.weight(1f), kind = ButtonKind.Alert, fontSize = 14.sp, glow = false)
            }
        }
    }
}
