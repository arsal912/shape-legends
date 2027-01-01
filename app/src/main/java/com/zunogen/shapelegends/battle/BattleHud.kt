package com.zunogen.shapelegends.battle

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.data.ControlSpot
import com.zunogen.shapelegends.game.engine.Outcome
import com.zunogen.shapelegends.game.model.SkillTemplate
import com.zunogen.shapelegends.game.procgen.Genome
import com.zunogen.shapelegends.game.util.Num
import com.zunogen.shapelegends.ui.components.IconPaths
import com.zunogen.shapelegends.ui.components.LocalFeedback
import com.zunogen.shapelegends.ui.components.ZIcon
import com.zunogen.shapelegends.ui.components.pressable
import com.zunogen.shapelegends.ui.fighter.ShapeFighter
import com.zunogen.shapelegends.ui.theme.RussoOne
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoColors
import com.zunogen.shapelegends.ui.theme.color

import kotlin.math.hypot
import kotlin.math.min

/** HUD values as Compose state, updated from [HudFrame] only when they change. */
@Stable
class HudUi {
    var timer by mutableIntStateOf(0)
    var outcome by mutableStateOf(Outcome.None)
    var freeze by mutableIntStateOf(0)
    var freezeSide by mutableIntStateOf(-1)
    var combo by mutableIntStateOf(0)
    val active = arrayOf(mutableIntStateOf(0), mutableIntStateOf(0))
    val tagCd = arrayOf(mutableIntStateOf(0), mutableIntStateOf(0))
    val hp = Array(2) { Array(3) { mutableFloatStateOf(1f) } }
    val ghost = Array(2) { mutableFloatStateOf(1f) }
    val alive = Array(2) { Array(3) { mutableStateOf(true) } }
    val hpNow = arrayOf(mutableLongStateOf(0), mutableLongStateOf(0))
    val hpMax = arrayOf(mutableLongStateOf(1), mutableLongStateOf(1))
    val energy = arrayOf(mutableFloatStateOf(0f), mutableFloatStateOf(0f))
    val cd = arrayOf(mutableIntStateOf(0), mutableIntStateOf(0))
    val cdMax = arrayOf(mutableIntStateOf(1), mutableIntStateOf(1))
    private var ghostHold = IntArray(2)

    fun update(f: HudFrame) {
        timer = f.timer; outcome = f.outcome; freeze = f.freeze; freezeSide = f.freezeSide; combo = f.combo
        for (s in 0..1) {
            active[s].intValue = f.active[s]; tagCd[s].intValue = f.tagCd[s]
            for (i in 0..2) { hp[s][i].floatValue = f.hp[s][i]; alive[s][i].value = f.alive[s][i] }
            hpNow[s].longValue = f.hpNow[s]; hpMax[s].longValue = f.hpMax[s]; energy[s].floatValue = f.energy[s]
            // Damage ghost: holds the old HP briefly, then drains toward the real value.
            val real = f.hp[s][f.active[s]]
            val g = ghost[s]
            if (real > g.floatValue) { g.floatValue = real; ghostHold[s] = 0 }
            else if (real < g.floatValue) { if (++ghostHold[s] > 30) g.floatValue = maxOf(real, g.floatValue - 0.01f) }
        }
        for (i in 0..1) { cd[i].intValue = f.cd[i]; cdMax[i].intValue = f.cdMax[i].coerceAtLeast(1) }
    }
}

private fun hpBrush(v: Float) = if (v <= 0.25f) Brush.verticalGradient(listOf(Color(0xFFF87171), Color(0xFFDC2626))) else Brush.verticalGradient(listOf(Color(0xFF4ADE80), Color(0xFF16A34A)))

/** Default control spots (design S30), as centre positions in design dp relative to the frame. */
object ControlDefaults {
    val spots = mapOf(
        "stick" to ControlSpot(80f, 284f), "ult" to ControlSpot(738f, 210f), "skill1" to ControlSpot(612f, 244f),
        "skill2" to ControlSpot(664f, 192f), "guard" to ControlSpot(632f, 318f), "attack" to ControlSpot(720f, 296f),
    )
    const val STICK = 112f; const val ULT = 72f; const val SKILL = 60f; const val GUARD = 60f; const val ATTACK = 88f
}

@Composable
fun BattleHud(
    session: BattleSession,
    frameWidth: Dp,
    controls: Map<String, ControlSpot>,
    controlsOpacity: Float,
    leftHanded: Boolean,
    floatingStick: Boolean,
    buttonScale: Float,
    onPause: () -> Unit,
    onModifierInfo: (String) -> Unit,
    onTagCooldown: (Int) -> Unit,
) {
    val ui = remember { HudUi() }
    val frame = remember { HudFrame() }
    LaunchedEffect(session) {
        while (true) {
            withFrameNanos { }
            session.readHud(frame)
            ui.update(frame)
        }
    }
    val plan = session.plan
    val battle = session.battle
    val fx = LocalFeedback.current
    val pSide = battle.sides[0]; val eSide = battle.sides[1]
    val pActive = ui.active[0].intValue; val eActive = ui.active[1].intValue
    val me = pSide.fighters[pActive]; val foe = eSide.fighters[eActive]
    val extra = (frameWidth.value - 800f).coerceAtLeast(0f)
    fun spot(key: String): ControlSpot {
        val d = controls[key] ?: ControlDefaults.spots.getValue(key)
        // Right-side controls stay anchored to the right edge on wider screens.
        val x = if (d.x > 400f) d.x + extra else d.x
        return d.copy(x = if (leftHanded) 800f + extra - x else x, scale = d.scale * buttonScale)
    }

    Box(Modifier.fillMaxSize()) {
        // Player panel.
        FighterPanel(Modifier.offset(24.dp, 12.dp), me.genome, me.setup.level, me.setup.skin, ui.hp[0][pActive].floatValue, ui.ghost[0].floatValue, ui.hpNow[0].longValue, ui.hpMax[0].longValue, ui.energy[0].floatValue, mirrored = false)
        // Bench / tag.
        Row(Modifier.offset(24.dp, 72.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val cdSec = (ui.tagCd[0].intValue + 59) / 60
            pSide.fighters.forEachIndexed { i, f ->
                if (i == pActive) return@forEachIndexed
                val ok = ui.alive[0][i].value
                val shape = RoundedCornerShape(999.dp)
                Box(
                    Modifier.size(44.dp).clip(shape).background(ZunoColors.surfaceRaised2).border(2.dp, f.genome.element.color(), shape)
                        .graphicsLayer { alpha = if (ok) 1f else 0.35f }
                        .pressable(label = if (cdSec > 0) "Tag ready in $cdSec seconds" else "Tag in your ${f.genome.element.label} ${f.genome.shapeClass.label}") {
                            when {
                                !ok -> Unit
                                cdSec > 0 -> onTagCooldown(cdSec)
                                else -> session.latch.tagTo(i)
                            }
                        },
                    contentAlignment = Alignment.TopCenter,
                ) {
                    ShapeFighter(f.genome, 50.dp, Modifier.requiredSize(50.dp, 55.dp), skin = f.setup.skin, showShadow = false)
                    if (cdSec > 0 && ok) Box(Modifier.fillMaxSize().background(Color(0xB80B1020)), contentAlignment = Alignment.Center) {
                        Text("$cdSec", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                    }
                    if (!ok) Box(Modifier.fillMaxSize().background(Color(0xB80B1020)), contentAlignment = Alignment.Center) { ZIcon(IconPaths.CLOSE, 18.dp, stroke = ZunoColors.feedbackDangerSoft) }
                }
            }
            if (pSide.fighters.size > 1) {
                Box(Modifier.clip(RoundedCornerShape(999.dp)).background(Color(0xB80B1020)).padding(horizontal = 8.dp, vertical = 2.dp)) {
                    Text("TAG", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = ZunoColors.textPrimary)
                }
            }
        }
        // Enemy panel (mirrored, right-anchored).
        FighterPanel(Modifier.align(Alignment.TopEnd).offset((-24).dp, 12.dp), foe.genome, foe.setup.level, foe.setup.skin, ui.hp[1][eActive].floatValue, ui.ghost[1].floatValue, ui.hpNow[1].longValue, ui.hpMax[1].longValue, ui.energy[1].floatValue, mirrored = true)
        // Advantage chip.
        val mult = me.genome.element.multiplierAgainst(foe.genome.element, 1.3, 0.8)
        val advText = when {
            mult > 1 -> "${me.genome.element.label} › ${foe.genome.element.label} · +30%"
            mult < 1 -> "${foe.genome.element.label} › ${me.genome.element.label} · −20%"
            else -> "${me.genome.element.label} vs ${foe.genome.element.label} · even"
        }
        Box(
            Modifier.align(Alignment.TopEnd).offset((-24).dp, 72.dp).height(24.dp).clip(RoundedCornerShape(999.dp))
                .background(if (mult > 1) Color(0xFFFF8A4C) else if (mult < 1) Color(0xFF7F1D1D) else Color(0xB80B1020)).padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) { Text(advText, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (mult > 1) Color(0xFF2A0D1C) else ZunoColors.textSoft) }

        // Centre: pause, timer, team dots, modifier.
        Box(Modifier.align(Alignment.TopCenter).width(152.dp).height(120.dp)) {
            val sq = RoundedCornerShape(14.dp)
            Box(
                Modifier.offset(0.dp, 12.dp).size(44.dp).clip(sq).background(Color(0xB80B1020)).border(1.dp, Color.White.copy(alpha = 0.16f), sq).pressable(label = "Pause") { onPause() },
                contentAlignment = Alignment.Center,
            ) { ZIcon(IconPaths.PAUSE, 18.dp, fill = ZunoColors.textPrimary) }
            val t = ui.timer
            val low = plan.setup.timeLimit > 0 && t <= 10
            Box(
                Modifier.offset(48.dp, 12.dp).width(56.dp).height(44.dp).clip(sq).background(Color(0xCC0B1020))
                    .border(1.dp, if (low) ZunoColors.feedbackDanger else Color.White.copy(alpha = 0.16f), sq)
                    .semantics { contentDescription = if (plan.setup.timeLimit > 0) "$t seconds left" else "No time limit" },
                contentAlignment = Alignment.Center,
            ) { Text(if (plan.setup.timeLimit > 0) "$t" else "∞", style = TextStyle(fontFamily = RussoOne, fontSize = 24.sp, color = if (low) Color(0xFFF87171) else ZunoColors.textPrimary)) }
            Row(Modifier.offset(28.dp, 60.dp).width(96.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.semantics { contentDescription = "Your team: ${pSide.fighters.indices.count { ui.alive[0][it].value }} fighters standing" }) {
                    pSide.fighters.indices.forEach { i -> Dot(if (ui.alive[0][i].value) ZunoColors.brandEnergy else Color(0x33FFFFFF)) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.semantics { contentDescription = "Enemy team: ${eSide.fighters.indices.count { ui.alive[1][it].value }} fighters standing" }) {
                    eSide.fighters.indices.forEach { i -> Dot(if (ui.alive[1][i].value) ZunoColors.feedbackDangerSoft else Color(0x33FFFFFF)) }
                }
            }
            plan.modifiers.firstOrNull()?.let { m ->
                val r = RoundedCornerShape(10.dp)
                Box(
                    Modifier.offset(54.dp, 74.dp).width(44.dp).height(32.dp).clip(r).background(Color(0xB80B1020)).border(1.dp, Color(0x99FF8A4C), r)
                        .pressable(label = "Modifier: ${m.label}") { onModifierInfo(plan.modifiers.joinToString("\n") { "${it.label}: ${it.text}" }) },
                    contentAlignment = Alignment.Center,
                ) { ZIcon(IconPaths.FLAME, 18.dp, fill = Color(0xFFFF8A4C)) }
            }
        }
        // Combo counter.
        if (ui.combo >= 2) {
            Row(
                Modifier.offset(24.dp, 126.dp).clip(RoundedCornerShape(12.dp)).background(Color(0x990B1020)).padding(horizontal = 10.dp, vertical = 4.dp)
                    .semantics { contentDescription = "${ui.combo} hits" },
                verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("${ui.combo}", style = TextStyle(fontFamily = RussoOne, fontSize = 30.sp, lineHeight = 34.sp, color = Color(0xFFFFD166)))
                Text("HITS", Modifier.padding(bottom = 6.dp), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 2.sp, color = ZunoColors.feedbackRewardSoft)
            }
        }

        // Controls.
        val alpha = controlsOpacity
        Joystick(session, spot("stick"), alpha, floatingStick, 800f + extra)
        val ultReady = ui.energy[0].floatValue >= 100f
        UltButton(spot("ult"), ui.energy[0].floatValue, ultReady, alpha) {
            if (ultReady) { fx.claim(); session.latch.press(InputLatch.ULT) } else fx.error()
        }
        for (slot in 0..1) {
            val sk = me.skill(slot)
            val cdT = ui.cd[slot].intValue
            SkillButton(spot(if (slot == 0) "skill1" else "skill2"), me.genome.element.color(), skillIcon(sk.template), cdT, ui.cdMax[slot].intValue, battle.silence, alpha,
                if (cdT > 0) "Skill ${slot + 1} ready in ${(cdT + 59) / 60} seconds" else "Skill ${slot + 1}: ${sk.name}") {
                if (cdT == 0 && !battle.silence) session.latch.press(if (slot == 0) InputLatch.SKILL1 else InputLatch.SKILL2) else fx.error()
            }
        }
        GuardButton(session, spot("guard"), alpha)
        AttackButton(session, spot("attack"), alpha)
    }
}

fun skillIcon(t: SkillTemplate?): String = when (t) {
    SkillTemplate.Projectile -> "M2 12 A4 4 0 1 0 10 12 A4 4 0 1 0 2 12 Z M12 11 H22 V13 H12 Z M12 7 H19 V9 H12 Z M12 15 H19 V17 H12 Z"
    SkillTemplate.DashStrike -> IconPaths.DASH
    SkillTemplate.Uppercut -> "M12 2 L19 10 H15 V22 H9 V10 H5 Z"
    SkillTemplate.AreaBurst -> IconPaths.SPARK
    SkillTemplate.Shield -> IconPaths.SHIELD
    SkillTemplate.HealOverTime -> "M9 2 H15 V9 H22 V15 H15 V22 H9 V15 H2 V9 H9 Z"
    SkillTemplate.Trap -> "M12 2 L22 20 H2 Z"
    SkillTemplate.Barrage -> "M2 5 H10 L13 8 L10 11 H2 Z M8 13 H16 L19 16 L16 19 H8 Z M13 3 H20 L23 6 L20 9 H13 Z"
    SkillTemplate.CounterStance -> "M4 4 L20 20 M20 4 L4 20 M2 2 H8 V4 H4 V8 H2 Z M22 22 H16 V20 H20 V16 H22 Z"
    SkillTemplate.Pull -> "M2 12 H16 M16 12 A4 4 0 1 0 24 12 A4 4 0 1 0 16 12 Z M6 8 L2 12 L6 16"
    null -> IconPaths.STAR
}

@Composable
private fun Dot(c: Color) = Box(Modifier.size(8.dp).clip(RoundedCornerShape(999.dp)).background(c))

@Composable
private fun FighterPanel(modifier: Modifier, g: Genome, level: Int, skin: Int, hp: Float, ghost: Float, hpNow: Long, hpMax: Long, energy: Float, mirrored: Boolean) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.width(292.dp).height(54.dp).clip(shape).background(Color(0xB80B1020))
            .padding(start = if (mirrored) 10.dp else 5.dp, end = if (mirrored) 5.dp else 10.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val portrait: @Composable () -> Unit = {
            val c = RoundedCornerShape(999.dp)
            Box(Modifier.size(44.dp).clip(c).background(ZunoColors.surfaceRaised2).border(2.dp, g.element.color(), c), contentAlignment = Alignment.TopCenter) {
                ShapeFighter(g, 50.dp, Modifier.requiredSize(50.dp, 55.dp), flip = mirrored, skin = skin, showShadow = false)
            }
        }
        if (!mirrored) portrait()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth().height(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val name: @Composable () -> Unit = { Text(g.name, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ZunoColors.textPrimary, maxLines = 1) }
                val lv: @Composable () -> Unit = { Text("Lv ${Num.compact(level.toLong())}", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (mirrored) ZunoColors.feedbackDangerSoft else ZunoColors.brandMint) }
                val hpT: @Composable () -> Unit = { Text("${Num.compact(hpNow)} / ${Num.compact(hpMax)}", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = ZunoColors.textPrimary, maxLines = 1) }
                if (!mirrored) { name(); lv(); Box(Modifier.weight(1f)); hpT() } else { hpT(); Box(Modifier.weight(1f)); lv(); name() }
            }
            val bar = RoundedCornerShape(6.dp)
            Box(
                Modifier.fillMaxWidth().height(12.dp).clip(bar).background(ZunoColors.surfaceRaised2).border(1.dp, Color.White.copy(alpha = 0.12f), bar)
                    .graphicsLayer { scaleX = if (mirrored) -1f else 1f },
            ) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(ghost.coerceIn(0f, 1f)).background(Color(0xFFFCA5A5)))
                Box(Modifier.fillMaxHeight().fillMaxWidth(hp.coerceIn(0f, 1f)).background(hpBrush(hp)))
            }
            Row(Modifier.fillMaxWidth().graphicsLayer { scaleX = if (mirrored) -1f else 1f }.semantics { contentDescription = "Energy ${energy.toInt()} percent" }, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (i in 0 until 5) {
                    val f = ((energy - i * 20f) / 20f).coerceIn(0f, 1f)
                    Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(ZunoColors.surfaceRaised2)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(f).background(ZunoColors.brandEnergy))
                    }
                }
            }
        }
        if (mirrored) portrait()
    }
}

private fun Modifier.controlAt(s: ControlSpot, size: Float): Modifier = this.offset((s.x - size * s.scale / 2).dp, (s.y - size * s.scale / 2).dp).size((size * s.scale).dp)

/**
 * Movement stick. Fixed: it stays where the layout puts it. Floating: a touch anywhere in the
 * stick's half of the lower screen centres the stick under the finger.
 */
@Composable
private fun Joystick(session: BattleSession, spot: ControlSpot, alpha: Float, floating: Boolean, frameW: Float) {
    var knob by remember { mutableStateOf(Offset.Zero) }
    var held by remember { mutableStateOf<Offset?>(null) }
    val size = ControlDefaults.STICK * spot.scale
    val shape = RoundedCornerShape(999.dp)
    val density = LocalDensity.current
    val leftSide = spot.x < frameW / 2
    val zoneX = if (!floating) spot.x - size / 2 else if (leftSide) 0f else frameW * 0.55f
    val zoneY = if (floating) 120f else spot.y - size / 2
    val zoneW = if (floating) frameW * 0.45f else size
    val zoneH = if (floating) 360f - zoneY else size
    Box(
        Modifier.offset(zoneX.dp, zoneY.dp).size(zoneW.dp, zoneH.dp)
            .semantics { contentDescription = "Movement joystick. Drag to move, push up to jump, double-tap a direction to dash." }
            .pointerInput(session, floating, zoneX, zoneY, size) {
                val radius = size.dp.toPx() / 2f
                var lastDir = 0
                var lastTapAt = 0L
                var lastTapDir = 0
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val c = if (floating) Offset(
                        down.position.x.coerceIn(radius, (this.size.width - radius).coerceAtLeast(radius)),
                        down.position.y.coerceIn(radius, (this.size.height - radius).coerceAtLeast(radius)),
                    ) else Offset(radius, radius)
                    if (floating) held = c
                    var jumped = false
                    fun apply(pos: Offset, t: Long) {
                        var d = pos - c
                        val len = hypot(d.x, d.y)
                        if (len > radius * 0.75f) d *= radius * 0.75f / len
                        knob = d
                        val nx = d.x / (radius * 0.75f)
                        val dir = if (nx > 0.3f) 1 else if (nx < -0.3f) -1 else 0
                        if (dir != 0 && dir != lastDir) {
                            if (dir == lastTapDir && t - lastTapAt < 280) session.latch.press(if (dir > 0) InputLatch.DASH_R else InputLatch.DASH_L)
                            lastTapDir = dir; lastTapAt = t
                        }
                        lastDir = dir
                        session.latch.moveX = dir
                        val ny = d.y / (radius * 0.75f)
                        if (ny < -0.6f && !jumped) { jumped = true; session.latch.press(InputLatch.JUMP) }
                        if (ny > -0.3f) jumped = false
                    }
                    apply(down.position, down.uptimeMillis)
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        if (ch.positionChange() != Offset.Zero) apply(ch.position, ch.uptimeMillis)
                        ch.consume()
                    }
                    knob = Offset.Zero; lastDir = 0; held = null
                    session.latch.moveX = 0
                }
            },
    ) {
        val centre = held?.let { with(density) { Offset(it.x.toDp().value, it.y.toDp().value) } } ?: Offset(spot.x - zoneX, spot.y - zoneY)
        Box(
            Modifier.offset((centre.x - size / 2).dp, (centre.y - size / 2).dp).size(size.dp).graphicsLayer { this.alpha = alpha }
                .clip(shape).background(Color(0x730B1020)).border(2.dp, Color.White.copy(alpha = 0.22f), shape),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size((size - 44f).dp).clip(shape).border(1.dp, Color.White.copy(alpha = 0.18f), shape))
            Box(
                Modifier.graphicsLayer { translationX = knob.x; translationY = knob.y }.size(46.dp)
                    .shadow(8.dp, shape).clip(shape).background(Color(0xD9F4F6FF)),
            )
        }
    }
}

/** A button that reacts on finger down (not release), as a fighting game needs. */
private fun Modifier.pressDown(onDown: () -> Unit, onUp: () -> Unit = {}): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val d = awaitFirstDown(requireUnconsumed = false)
        onDown()
        d.consume()
        while (true) {
            val ev = awaitPointerEvent()
            val ch = ev.changes.firstOrNull { it.id == d.id } ?: break
            ch.consume()
            if (!ch.pressed) break
        }
        onUp()
    }
}

@Composable
private fun AttackButton(session: BattleSession, spot: ControlSpot, alpha: Float) {
    val fx = LocalFeedback.current
    var pressed by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(999.dp)
    Box(
        Modifier.controlAt(spot, ControlDefaults.ATTACK).graphicsLayer { this.alpha = alpha; val s = if (pressed) 0.94f else 1f; scaleX = s; scaleY = s }
            .shadow(14.dp, shape, ambientColor = ZunoColors.brandIndigo, spotColor = ZunoColors.brandIndigo)
            .clip(shape).background(Brush.radialGradient(listOf(Color(0xFF8B5CF6), ZunoColors.brandIndigo), center = Offset(0.35f * 264, 0.3f * 264), radius = 200f))
            .border(2.dp, Color.White.copy(alpha = 0.35f), shape)
            .semantics { contentDescription = "Attack. Tap repeatedly to combo" }
            .pressDown({ pressed = true; fx.tap(); session.latch.press(InputLatch.ATTACK) }, { pressed = false }),
        contentAlignment = Alignment.Center,
    ) { ZIcon(IconPaths.SWORD_FULL, 38.dp, fill = Color.White) }
}

@Composable
private fun GuardButton(session: BattleSession, spot: ControlSpot, alpha: Float) {
    var held by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(999.dp)
    Box(
        Modifier.controlAt(spot, ControlDefaults.GUARD).graphicsLayer { this.alpha = alpha }.clip(shape)
            .background(if (held) Color(0xFF1E2A5A) else Color(0xB80B1020)).border(2.dp, if (held) ZunoColors.brandMint else Color(0x99C9D2F2), shape)
            .semantics { contentDescription = "Guard. Tap just before a hit for Perfect Guard" }
            .pressDown({ held = true; session.latch.guard = true }, { held = false; session.latch.guard = false }),
        contentAlignment = Alignment.Center,
    ) { ZIcon(IconPaths.SHIELD, 26.dp, stroke = ZunoColors.textSoft, strokeWidth = 2f) }
}

@Composable
private fun SkillButton(spot: ControlSpot, color: Color, icon: String, cd: Int, cdMax: Int, silenced: Boolean, alpha: Float, label: String, onPress: () -> Unit) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        Modifier.controlAt(spot, ControlDefaults.SKILL).graphicsLayer { this.alpha = alpha * if (silenced) 0.45f else 1f }.clip(shape)
            .background(Color(0xB80B1020)).border(2.dp, color, shape)
            .semantics { contentDescription = if (silenced) "Skills are sealed by Silence" else label }
            .pressDown(onPress),
        contentAlignment = Alignment.Center,
    ) {
        ZIcon(icon, 26.dp, fill = color)
        if (cd > 0) {
            val frac = cd.toFloat() / cdMax
            Canvas(Modifier.fillMaxSize()) { drawArc(Color(0xC70B1020), -90f, 360f * frac, true, size = Size(size.width, size.height)) }
            Text("${(cd + 59) / 60}", style = TextStyle(fontFamily = RussoOne, fontSize = 20.sp, color = Color.White))
        }
    }
}

@Composable
private fun UltButton(spot: ControlSpot, energy: Float, ready: Boolean, alpha: Float, onPress: () -> Unit) {
    val pulse = if (ready) rememberInfiniteTransition(label = "ult").animateFloat(0f, 1f, infiniteRepeatable(tween(1000), RepeatMode.Restart), label = "p").value else 0f
    val shape = RoundedCornerShape(999.dp)
    Box(
        Modifier.controlAt(spot, ControlDefaults.ULT).graphicsLayer { this.alpha = alpha }
            .semantics { contentDescription = if (ready) "Ultimate ready" else "Ultimate charging, ${energy.toInt()} percent" }
            .pressDown(onPress),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            if (ready) drawCircle(Color(0xFF22D3EE).copy(alpha = 0.7f * (1 - pulse)), radius = size.width / 2 + 10.dp.toPx() * pulse)
            drawCircle(Color.White.copy(alpha = 0.14f))
            drawArc(Color(0xFF22D3EE), -90f, 360f * min(1f, energy / 100f), true)
        }
        Column(
            Modifier.padding(4.dp).fillMaxSize().clip(shape)
                .background(if (ready) Brush.radialGradient(listOf(Color(0xFF67E8F9), Color(0xFF0891B2))) else Brush.linearGradient(listOf(ZunoColors.surfaceRaised, ZunoColors.surfaceRaised))),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            ZIcon(IconPaths.STAR_BIG, 26.dp, fill = if (ready) Color.White else ZunoColors.textOnDisabled)
            Text("ULT", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.sp, color = if (ready) Color.White else ZunoColors.textOnDisabled)
        }
    }
}

/** Ultimate cut-in from the design: skewed element band, the fighter, and the Ultimate's name. */
@Composable
fun BoxScope.UltimateCutIn(g: Genome, skin: Int, name: String) {
    val stamp = remember { Animatable(1.6f) }
    LaunchedEffect(Unit) { stamp.animateTo(1f, tween(350)) }
    val e = g.element.color()
    Box(Modifier.fillMaxSize().background(Color(0xB8050814))) {
        Box(Modifier.fillMaxWidth().height(136.dp).offset(y = 112.dp).rotate(-6f).graphicsLayer { scaleX = 1.2f }
            .background(Brush.horizontalGradient(listOf(e, e.copy(alpha = 0.8f).compositeLight(), Color(0xFFFFD166)))))
        ShapeFighter(g, 150.dp, Modifier.offset(110.dp, 96.dp), pose = com.zunogen.shapelegends.game.model.Pose.Victory, skin = skin)
        Column(Modifier.offset(290.dp, 150.dp).graphicsLayer { scaleX = stamp.value; scaleY = stamp.value }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("ULTIMATE", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 3.sp, color = Color(0xFF2A0D1C))
            Text(name.uppercase(), style = TextStyle(fontFamily = RussoOne, fontSize = 38.sp, lineHeight = 40.sp, color = Color.White, shadow = androidx.compose.ui.graphics.Shadow(Color(0xFF5C1608), Offset(0f, 6f), 0f)))
        }
    }
}

private fun Color.compositeLight(): Color = Color(red + (1 - red) * 0.35f, green + (1 - green) * 0.35f, blue + (1 - blue) * 0.35f, 1f)

