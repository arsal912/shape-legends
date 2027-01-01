package com.zunogen.shapelegends.battle

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.feature.settings.ZToggle
import com.zunogen.shapelegends.game.engine.DummyMode
import com.zunogen.shapelegends.game.util.Num
import com.zunogen.shapelegends.ui.components.IconPaths
import com.zunogen.shapelegends.ui.components.SectionLabel
import com.zunogen.shapelegends.ui.components.ZButton
import com.zunogen.shapelegends.ui.components.ButtonKind
import com.zunogen.shapelegends.ui.components.ZIcon
import com.zunogen.shapelegends.ui.components.pressable
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoColors

/**
 * S66 · Training, layered over a normal battle: counters, an input log, and an options panel
 * (dummy behaviour, infinite Energy, hitboxes, input log, reset). The battle pauses while the
 * panel is open. Nothing here is saved or rewarded.
 */
@Composable
fun BoxScope.TrainingOverlay(session: BattleSession, paused: Boolean, onExit: () -> Unit) {
    val rules = session.battle.trainer
    var panel by rememberSaveable { mutableStateOf(true) }
    var dummy by rememberSaveable { mutableStateOf(rules.dummy) }
    var infinite by rememberSaveable { mutableStateOf(rules.infiniteEnergy) }
    var hitboxes by rememberSaveable { mutableStateOf(true) }
    var inputs by rememberSaveable { mutableStateOf(true) }
    var combo by remember { mutableIntStateOf(0) }
    var total by remember { mutableDoubleStateOf(0.0) }
    var baseline by remember { mutableDoubleStateOf(0.0) }
    var energy by remember { mutableDoubleStateOf(0.0) }
    val log = remember { mutableStateListOf<String>() }

    fun add(label: String) { log.add(label); while (log.size > 8) log.removeAt(0) }

    DisposableEffect(session) {
        session.latch.trace = { bit ->
            val label = when (bit) {
                InputLatch.ATTACK -> "A"; InputLatch.SKILL1 -> "S1"; InputLatch.SKILL2 -> "S2"; InputLatch.ULT -> "U"
                InputLatch.JUMP -> "J"; InputLatch.DASH_L -> "←←"; InputLatch.DASH_R -> "→→"; InputLatch.TAG -> "T"; else -> null
            }
            if (label != null) android.os.Handler(android.os.Looper.getMainLooper()).post { add(label) }
        }
        onDispose { session.latch.trace = null }
    }
    // Keep the engine and renderer in step with the options, and poll the counters.
    LaunchedEffect(session) {
        var guarding = false
        while (true) {
            withFrameNanos { }
            rules.dummy = dummy
            rules.infiniteEnergy = infinite
            session.renderer?.showHitboxes = hitboxes
            val side = session.battle.sides[0]
            combo = session.battle.sides[1].f.comboTaken
            total = side.fighters.sumOf { it.damageDealt.toDouble() }
            energy = side.f.energy
            if (session.latch.guard != guarding) { guarding = session.latch.guard; if (guarding) add("G") }
        }
    }
    LaunchedEffect(panel, paused) { session.paused = panel || paused }

    // Counters, under the timer.
    Column(
        Modifier.align(Alignment.TopCenter).padding(top = 84.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xB80B1020)).padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row {
            Text("Combo ", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
            Text("$combo", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFFFFD166))
            Text(" · Total ", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
            Text(Num.full((total - baseline).toLong().coerceAtLeast(0)), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.textPrimary)
        }
        Row {
            Text("Energy ", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
            Text(if (infinite) "∞" else "${energy.toInt()}%", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.brandEnergy)
        }
    }
    // Options button.
    val pill = RoundedCornerShape(12.dp)
    Row(
        Modifier.align(Alignment.TopCenter).padding(top = 136.dp).height(36.dp).clip(pill).background(Color(0xD9121933)).border(1.dp, Color.White.copy(alpha = 0.16f), pill)
            .pressable(label = "Training options") { panel = true }.padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ZIcon(IconPaths.SETTINGS, 16.dp, stroke = ZunoColors.textPrimary, strokeWidth = 2f)
        Text("Training options", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ZunoColors.textPrimary)
    }
    // Input log, between the stick and the buttons.
    if (inputs) Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        (log.ifEmpty { listOf("—") }).forEach { k ->
            Box(Modifier.height(28.dp).width(if (k.length > 1) 34.dp else 28.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xCC0B1020)).border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center) {
                Text(k, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.textPrimary)
            }
        }
    }

    if (panel) {
        BackHandler { panel = false }
        Box(Modifier.fillMaxSize().background(Color(0x66050814)).clickable(remember { MutableInteractionSource() }, null) { panel = false })
        val shape = RoundedCornerShape(18.dp)
        Column(
            Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 24.dp, bottom = 12.dp).width(280.dp).fillMaxHeight().clip(shape)
                .background(ZunoColors.surfaceRaised).border(1.dp, Color.White.copy(alpha = 0.08f), shape)
                .clickable(remember { MutableInteractionSource() }, null) {}.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SectionLabel("DUMMY")
            val modes = listOf(DummyMode.Stand to "Stand still", DummyMode.Block to "Always block", DummyMode.FightBack to "Fight back", DummyMode.Random to "Random")
            modes.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { (m, label) ->
                        val on = dummy == m
                        val r = RoundedCornerShape(10.dp)
                        Box(Modifier.weight(1f).height(36.dp).clip(r).background(if (on) Color(0xFF2E2A7A) else ZunoColors.surfaceBase)
                            .border(1.dp, if (on) Color(0xFF8B5CF6) else Color.White.copy(alpha = 0.14f), r)
                            .pressable(role = Role.RadioButton, label = label) { dummy = m }, contentAlignment = Alignment.Center) {
                            Text(label, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = if (on) Color.White else ZunoColors.textSoft)
                        }
                    }
                }
            }
            SectionLabel("OPTIONS", Modifier.padding(top = 2.dp))
            OptionRow("Infinite Energy", infinite) { infinite = it }
            OptionRow("Show hitboxes", hitboxes) { hitboxes = it }
            OptionRow("Show inputs", inputs) { inputs = it }
            Box(Modifier.weight(1f))
            ZButton("Reset position and counters", {
                rules.resetRequested = true
                baseline = total
                log.clear()
            }, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary, height = 36.dp, radius = 12.dp, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ZButton("Exit", onExit, Modifier.width(90.dp), kind = ButtonKind.Secondary, height = 40.dp, radius = 12.dp, fontSize = 13.sp)
                ZButton("Train", { panel = false }, Modifier.weight(1f), height = 40.dp, radius = 12.dp, fontSize = 14.sp, glow = false)
            }
        }
    }
}

@Composable
private fun OptionRow(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textPrimary)
        ZToggle(on, label, onChange)
    }
}
