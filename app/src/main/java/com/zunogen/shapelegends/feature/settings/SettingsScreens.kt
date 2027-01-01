package com.zunogen.shapelegends.feature.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.BuildConfig
import com.zunogen.shapelegends.LocalApp
import com.zunogen.shapelegends.battle.ControlDefaults
import com.zunogen.shapelegends.data.ControlSpot
import com.zunogen.shapelegends.data.GraphicsQuality
import com.zunogen.shapelegends.data.SaveTransfer
import com.zunogen.shapelegends.data.Settings
import com.zunogen.shapelegends.feature.common.DesignStage
import com.zunogen.shapelegends.feature.ftue.LegalDialog
import com.zunogen.shapelegends.feature.ftue.LegalText
import com.zunogen.shapelegends.feature.ftue.ZunogenLogo
import com.zunogen.shapelegends.ui.components.ButtonKind
import com.zunogen.shapelegends.ui.components.Glow
import com.zunogen.shapelegends.ui.components.IconPaths
import com.zunogen.shapelegends.ui.components.LocalFeedback
import com.zunogen.shapelegends.ui.components.LocalToaster
import com.zunogen.shapelegends.ui.components.ScreenHeader
import com.zunogen.shapelegends.ui.components.ZButton
import com.zunogen.shapelegends.ui.components.ZDialog
import com.zunogen.shapelegends.ui.components.ZIcon
import com.zunogen.shapelegends.ui.components.pressable
import com.zunogen.shapelegends.ui.components.screenBackground
import com.zunogen.shapelegends.ui.theme.LocalFrameSize
import com.zunogen.shapelegends.ui.theme.RussoOne
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

interface SettingsNav { fun back(); fun controls(); fun howToPlay(); fun data(); fun about(); fun restart() }

/** A row with label, optional hint and a control on the right. */
@Composable
private fun SettingRow(label: String, hint: String? = null, control: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(label, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = ZunoColors.textPrimary)
            if (hint != null) Text(hint, fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
        }
        control()
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.06f)))
}

/** Slider 0..1 drawn in the design's style; drag or tap anywhere on the track. */
@Composable
fun ZSlider(value: Float, onChange: (Float) -> Unit, label: String, width: Int = 220) {
    Box(Modifier.width(width.dp).height(32.dp).semantics { contentDescription = "$label ${(value * 100).roundToInt()} percent" }
        .pointerInput(Unit) {
            detectDragGestures(onDragStart = { onChange((it.x / size.width).coerceIn(0f, 1f)) }) { ch, _ -> onChange((ch.position.x / size.width).coerceIn(0f, 1f)) }
        }
        .pointerInput(Unit) { detectTapGestures { onChange((it.x / size.width).coerceIn(0f, 1f)) } },
        contentAlignment = Alignment.CenterStart) {
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(ZunoColors.surfaceRaised2))
        Box(Modifier.fillMaxWidth(value.coerceIn(0f, 1f)).height(6.dp).clip(RoundedCornerShape(3.dp)).background(ZunoColors.brandViolet))
        Box(Modifier.offset(x = ((width - 20) * value).dp).size(20.dp).clip(RoundedCornerShape(999.dp)).background(Color.White))
    }
}

@Composable
fun ZToggle(on: Boolean, label: String, onChange: (Boolean) -> Unit) {
    Box(Modifier.width(52.dp).height(44.dp).pressable(role = Role.Switch, label = "$label, ${if (on) "on" else "off"}", cue = { it.toggle() }) { onChange(!on) }, contentAlignment = Alignment.Center) {
        Box(Modifier.width(44.dp).height(24.dp).clip(RoundedCornerShape(999.dp)).background(if (on) ZunoColors.feedbackSuccess else ZunoColors.disabledFill)) {
            Box(Modifier.offset(if (on) 23.dp else 3.dp, 3.dp).size(18.dp).clip(RoundedCornerShape(999.dp)).background(Color.White))
        }
    }
}

@Composable
fun ZSegment(options: List<String>, selected: String, onPick: (String) -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(12.dp)).background(ZunoColors.surfaceBase).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { o ->
            val on = o == selected
            Box(Modifier.heightIn(min = 36.dp).width(56.dp.coerceAtLeast((o.length * 8 + 20).dp)).clip(RoundedCornerShape(10.dp)).background(if (on) ZunoColors.brandIndigo else Color.Transparent)
                .pressable(role = Role.RadioButton, label = o) { onPick(o) }, contentAlignment = Alignment.Center) {
                Text(o, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = if (on) Color.White else ZunoColors.textSoft)
            }
        }
    }
}

@Composable
private fun LinkButton(cta: String, danger: Boolean = false, onClick: () -> Unit) {
    val r = RoundedCornerShape(12.dp)
    Box(Modifier.height(38.dp).clip(r).background(ZunoColors.surfaceRaised2).border(1.dp, if (danger) Color(0x99EF4444) else Color.White.copy(alpha = 0.16f), r).pressable(onClick = onClick).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
        Text(cta, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = if (danger) ZunoColors.feedbackDangerText else ZunoColors.textPrimary)
    }
}

/** S90 · Settings: nine tabs, every control applied immediately and saved. */
@Composable
fun SettingsScreen(nav: SettingsNav) {
    val app = LocalApp.current
    val settings by app.store.settings.collectAsState()
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    fun set(f: (Settings) -> Settings) = scope.launch { app.store.updateSettings(f); app.audio.refreshVolumes() }
    val tabs = listOf("Audio", "Graphics", "Controls", "Gameplay", "Accessibility", "Language", "Notifications", "Data", "About")
    var asking by remember { mutableStateOf("") }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val which = asking
        asking = ""
        if (granted) set { if (which == "season") it.copy(seasonReminder = true) else it.copy(reminders = true) }
    }
    fun turnOn(which: String, apply: (Settings) -> Settings) {
        val need = android.os.Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(app.app, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        if (need) { asking = which; notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS) } else set(apply)
    }
    val st = settings
    // Alarms follow the toggles.
    androidx.compose.runtime.LaunchedEffect(st.reminders, st.seasonReminder) { com.zunogen.shapelegends.Reminders.sync(app) }
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(400f, 120f, 420f, 200f, Color(0xFF1A1F48)))) {
        DesignStage {
            ScreenHeader("Settings", nav::back, "Back", top = 10.dp)
            Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 62.dp).fillMaxWidth().height(40.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tabs.forEachIndexed { i, label ->
                    val on = i == tab
                    val r = RoundedCornerShape(12.dp)
                    Box(Modifier.height(40.dp).clip(r).background(if (on) Color(0xFF2E2A7A) else ZunoColors.surfaceRaised).border(1.dp, if (on) Color(0xFF8B5CF6) else ZunoColors.lineDefault, r)
                        .pressable(role = Role.Tab) { tab = i }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Text(label, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = if (on) Color.White else ZunoColors.textSoft)
                    }
                }
            }
            val panel = RoundedCornerShape(18.dp)
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 112.dp).fillMaxWidth().height(236.dp).clip(panel).background(Color(0xE6121933)).border(1.dp, Color.White.copy(alpha = 0.08f), panel)
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
                when (tab) {
                    0 -> {
                        SettingRow("Music") { ZSlider(st.music, { v -> set { it.copy(music = v) } }, "Music") }
                        SettingRow("Sound effects") { ZSlider(st.sfx, { v -> set { it.copy(sfx = v) } }, "Sound effects") }
                        SettingRow("Voices", "Fighter battle shouts") { ZSlider(st.voice, { v -> set { it.copy(voice = v) } }, "Voices") }
                        SettingRow("Vibration") { ZSlider(st.haptics, { v -> set { it.copy(haptics = v) } }, "Vibration") }
                        SettingRow("Mute everything") { ZToggle(st.mute, "Mute everything") { v -> set { it.copy(mute = v) } } }
                    }
                    1 -> {
                        SettingRow("Quality", "Auto picks the best look your phone can run smoothly") {
                            ZSegment(listOf("Low", "Medium", "High", "Auto"), st.graphics.name) { v -> set { it.copy(graphics = GraphicsQuality.valueOf(v)) } }
                        }
                        SettingRow("Frame rate", "90 and 120 only show on screens that support them") { ZSegment(listOf("30", "60", "90", "120"), st.fps.toString()) { v -> set { it.copy(fps = v.toInt()) } } }
                        SettingRow("Screen shake") { ZToggle(st.screenShake, "Screen shake") { v -> set { it.copy(screenShake = v) } } }
                        SettingRow("Damage numbers") { ZToggle(st.damageNumbers, "Damage numbers") { v -> set { it.copy(damageNumbers = v) } } }
                    }
                    2 -> {
                        SettingRow("Joystick") { ZSegment(listOf("Floating", "Fixed"), if (st.floatingStick) "Floating" else "Fixed") { v -> set { it.copy(floatingStick = v == "Floating") } } }
                        SettingRow("Button size") { ZSlider((st.buttonScale - 0.7f) / 0.7f, { v -> set { it.copy(buttonScale = 0.7f + v * 0.7f) } }, "Button size") }
                        SettingRow("Button opacity") { ZSlider((st.controlsOpacity - 0.3f) / 0.7f, { v -> set { it.copy(controlsOpacity = 0.3f + v * 0.7f) } }, "Button opacity") }
                        SettingRow("Left-handed layout", "Swap the joystick and the buttons") { ZToggle(st.leftHanded, "Left-handed layout") { v -> set { it.copy(leftHanded = v) } } }
                        SettingRow("Button layout", "Move and resize the battle buttons") { LinkButton("Edit layout", onClick = nav::controls) }
                    }
                    3 -> {
                        SettingRow("Skip reward animations") { ZToggle(st.skipRewardAnimations, "Skip reward animations") { v -> set { it.copy(skipRewardAnimations = v) } } }
                        SettingRow("Confirm before recycling", "Legendary and Mythic Shapes always ask first") { ZToggle(st.confirmRecycle, "Confirm before recycling") { v -> set { it.copy(confirmRecycle = v) } } }
                        SettingRow("Battle speed on cleared stages") { ZSegment(listOf("1×", "1.5×"), if (st.fastCleared) "1.5×" else "1×") { v -> set { it.copy(fastCleared = v == "1.5×") } } }
                        SettingRow("Auto-pick team before battles") { ZToggle(st.autoTeam, "Auto-pick team") { v -> set { it.copy(autoTeam = v) } } }
                    }
                    4 -> {
                        SettingRow("Colour-blind element patterns", "Adds a pattern to every element, not just colour") { ZToggle(st.colorblind, "Colour-blind patterns") { v -> set { it.copy(colorblind = v) } } }
                        SettingRow("Reduce motion", "Turns off shakes, flashes and big animations") { ZToggle(st.reduceMotion, "Reduce motion") { v -> set { it.copy(reduceMotion = v) } } }
                        SettingRow("Larger text", "Makes all text 20% bigger") { ZToggle(st.largerText, "Larger text") { v -> set { it.copy(largerText = v) } } }
                    }
                    5 -> {
                        SettingRow("Language") { ZSegment(listOf("English"), "English") { } }
                        SettingRow("More languages", "Every word in the game is ready to translate. New languages arrive in updates.") { }
                    }
                    6 -> {
                        SettingRow("Daily reward reminder", if (st.reminders) "A gentle reminder in the evening" else "Off by default") {
                            ZToggle(st.reminders, "Daily reward reminder") { v -> if (v) turnOn("daily") { it.copy(reminders = true) } else set { it.copy(reminders = false) } }
                        }
                        SettingRow("Season ending reminder", "One reminder, 1 day before the season ends") { ZToggle(st.seasonReminder, "Season ending reminder") { v -> if (v) turnOn("season") { it.copy(seasonReminder = true) } else set { it.copy(seasonReminder = false) } } }
                    }
                    7 -> {
                        SettingRow("Export save", "Save a backup file you can keep or move to a new phone") { LinkButton("Export", onClick = nav::data) }
                        SettingRow("Import save", "Load a backup file") { LinkButton("Import", onClick = nav::data) }
                        SettingRow("Reset progress", "Start over from the very beginning") { LinkButton("Reset…", true, nav::data) }
                    }
                    else -> {
                        SettingRow("About Shape Legends", "Version ${BuildConfig.VERSION_NAME.substringBefore('-')} (${BuildConfig.VERSION_CODE}) · made by Zunogen") { LinkButton("Open", onClick = nav::about) }
                        SettingRow("How to play", "Controls, elements and modes") { LinkButton("Open", onClick = nav::howToPlay) }
                    }
                }
            }
        }
    }
}

/** S91 · Controls editor: drag to move, size and opacity sliders, reset, save. */
@Composable
fun ControlsEditorScreen(onDone: () -> Unit) {
    val app = LocalApp.current
    val settings by app.store.settings.collectAsState()
    val scope = rememberCoroutineScope()
    val fx = LocalFeedback.current
    val extra = (LocalFrameSize.current.width.value - 800f).coerceAtLeast(0f)
    val names = mapOf("stick" to "Joystick", "attack" to "Attack", "guard" to "Guard", "skill1" to "Skill 1", "skill2" to "Skill 2", "ult" to "Ultimate")
    val sizes = mapOf("stick" to ControlDefaults.STICK, "attack" to ControlDefaults.ATTACK, "guard" to ControlDefaults.GUARD, "skill1" to ControlDefaults.SKILL, "skill2" to ControlDefaults.SKILL, "ult" to ControlDefaults.ULT)
    var spots by remember { mutableStateOf(names.keys.associateWith { k -> settings.controls[k] ?: ControlDefaults.spots.getValue(k) }) }
    var sel by remember { mutableStateOf("attack") }
    var alpha by remember { mutableStateOf(settings.controlsOpacity) }
    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF2A1220), Color(0xFF12070F))))) {
        DesignStage {
            Box(Modifier.fillMaxSize()) {
                spots.forEach { (k, sp) ->
                    val size = sizes.getValue(k) * sp.scale * settings.buttonScale
                    val x = if (sp.x > 400f) sp.x + extra else sp.x
                    val on = k == sel
                    val r = RoundedCornerShape(999.dp)
                    Box(
                        Modifier.offset((x - size / 2).dp, (sp.y - size / 2).dp).size(size.dp).graphicsLayer { this.alpha = alpha }.clip(r)
                            .background(if (k == "attack") ZunoColors.brandIndigo else Color(0xB80B1020)).border(if (on) 3.dp else 2.dp, if (on) ZunoColors.brandEnergy else Color.White.copy(alpha = 0.35f), r)
                            .pointerInput(k) {
                                detectDragGestures(onDragStart = { sel = k }) { ch, drag ->
                                    ch.consume()
                                    val d = density
                                    spots = spots + (k to spots.getValue(k).let { it.copy(x = (it.x + drag.x / d).coerceIn(30f, 770f + extra), y = (it.y + drag.y / d).coerceIn(80f, 340f)) })
                                }
                            }
                            .pressable(label = "${names[k]}, drag to move") { sel = k },
                        contentAlignment = Alignment.Center,
                    ) { Text(names.getValue(k), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.White, textAlign = TextAlign.Center) }
                }
            }
            Row(Modifier.offset(24.dp, 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { ZButton("Cancel", onDone, kind = ButtonKind.Secondary, height = 40.dp, radius = 12.dp, fontSize = 13.sp) }
            Row(Modifier.align(Alignment.TopCenter).padding(top = 14.dp).width(500.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xE60B1020)).padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.width(86.dp)) {
                    Text(names.getValue(sel), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.textPrimary)
                    Text("Drag to move", fontFamily = Rubik, fontSize = 11.sp, color = ZunoColors.textSecondary)
                }
                Text("Size", fontFamily = Rubik, fontSize = 11.sp, color = ZunoColors.textSecondary)
                ZSlider((spots.getValue(sel).scale - 0.7f) / 0.7f, { v -> spots = spots + (sel to spots.getValue(sel).copy(scale = 0.7f + v * 0.7f)) }, "Size", 90)
                Text("Opacity", fontFamily = Rubik, fontSize = 11.sp, color = ZunoColors.textSecondary)
                ZSlider((alpha - 0.3f) / 0.7f, { v -> alpha = 0.3f + v * 0.7f }, "Opacity", 80)
                ZButton("Reset", { spots = ControlDefaults.spots; alpha = 0.9f }, kind = ButtonKind.Secondary, height = 34.dp, radius = 10.dp, fontSize = 12.sp)
            }
            ZButton("Save", {
                fx.confirm()
                scope.launch { app.store.updateSettings { it.copy(controls = spots, controlsOpacity = alpha) }; onDone() }
            }, Modifier.align(Alignment.TopEnd).padding(end = 24.dp, top = 14.dp), height = 40.dp, radius = 12.dp, fontSize = 14.sp, glow = false)
        }
    }
}

/** S92 · How to play. */
@Composable
fun HowToPlayScreen(onBack: () -> Unit, onReplayTutorial: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val pages = listOf(
        "Controls" to listOf("Drag the stick to walk. Push up to jump. Double-tap a direction to dash.", "Tap Attack again and again for a 4-hit combo. The 4th hit knocks down.",
            "Hold Guard to block. Tap it just before a hit for a Perfect Guard: no damage, +15 Energy and a counter window.", "Skills have cooldowns. The ring shows when they are ready.",
            "Energy fills as you hit and get hit. At 100, the Ultimate button glows. Tap it for a big cinematic flurry.", "Tap a teammate on the left to tag them in. They enter with a free strike. Tag has an 8 s cooldown."),
        "Elements" to listOf("Fire beats Air, Air beats Earth, Earth beats Water, Water beats Fire.", "Light and Shadow beat each other.", "An advantage deals +30% damage; a disadvantage deals −20%.",
            "Element skills add effects: Fire burns, Water soaks and slows, Earth staggers, Air blows back, Light heals you, Shadow drains HP."),
        "Shapes" to listOf("Every Shape is generated just for you. Rarity sets its base stats.", "Level up with Coins. Ascend with Essence to add a star, raise the level cap and unlock skins.",
            "Forge new Shapes with Forge Cores. Fuse two Shapes into a new one that inherits from both.", "Recycle spare Shapes for Essence. Lock your favourites to protect them."),
        "Modes" to listOf("Campaign: endless chapters with star goals and bosses.", "Tower: climb floor after floor; every 10th is a boss.", "Arena: fight generated rivals and climb the ranks.",
            "Challenges: daily, weekly and 3-day trials with special rules.", "Seasons: 28 days with a free pass, missions and a local leaderboard."),
    )
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(400f, 120f, 420f, 200f, Color(0xFF1E1A52)))) {
        DesignStage {
            ScreenHeader("How to play", onBack, "Back", top = 10.dp) { ZButton("Replay tutorial", onReplayTutorial, kind = ButtonKind.Secondary, height = 40.dp, radius = 12.dp, fontSize = 13.sp) }
            Column(Modifier.offset(24.dp, 64.dp).width(180.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                pages.forEachIndexed { i, (t, _) ->
                    val on = i == page
                    Box(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(12.dp)).background(if (on) ZunoColors.surfaceRaised2 else ZunoColors.surfaceRaised)
                        .border(2.dp, if (on) ZunoColors.brandViolet else Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp)).pressable(role = Role.Tab) { page = i }.padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                        Text(t, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ZunoColors.textPrimary)
                    }
                }
            }
            Column(Modifier.align(Alignment.TopEnd).offset((-24).dp, 64.dp).width(560.dp).height(284.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xE6121933))
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp)).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(pages[page].first, style = TextStyle(fontFamily = RussoOne, fontSize = 22.sp, color = ZunoColors.textPrimary))
                pages[page].second.forEach { line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ZIcon(IconPaths.CHECK, 16.dp, stroke = ZunoColors.brandMint, strokeWidth = 3f)
                        Text(line, fontFamily = Rubik, fontSize = 14.sp, lineHeight = 20.sp, color = ZunoColors.textSoft)
                    }
                }
            }
        }
    }
}

/** S93 · Save data: export, import (with checksum and backup) and reset (type RESET). */
@Composable
fun DataScreen(nav: SettingsNav) {
    val app = LocalApp.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var dialog by rememberSaveable { mutableStateOf("") }
    var pending by remember { mutableStateOf<com.zunogen.shapelegends.game.save.SaveState?>(null) }
    var word by rememberSaveable { mutableStateOf("") }
    val stamp = java.time.LocalDate.now().toString()
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(SaveTransfer.export(app.store, app.store.current, app.time.now()).toByteArray()) } != null }.getOrDefault(false)
            }
            dialog = if (ok) "exported" else "exportError"
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val text = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes().takeIf { b -> b.size < 8_000_000 }?.toString(Charsets.UTF_8) } }.getOrNull() }
            when (val r = text?.let { SaveTransfer.parse(app.store, it) } ?: SaveTransfer.ImportResult.NotASave) {
                is SaveTransfer.ImportResult.Ok -> { pending = r.save; dialog = "importConfirm" }
                SaveTransfer.ImportResult.TooNew -> dialog = "tooNew"
                else -> dialog = "importError"
            }
        }
    }
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(400f, 120f, 420f, 200f, Color(0xFF1A1F48)))) {
        DesignStage {
            ScreenHeader("Save data", nav::back, "Back to settings", top = 10.dp)
            Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 64.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DataCard("Export save", "Saves one backup file. Android asks where to put it, for example Downloads or Google Drive.", "M12 3 V15 M7 10 L12 15 L17 10 M4 19 H20", Color(0x595EEAD4), ZunoColors.brandMint) {
                    ZButton("Export", { exportLauncher.launch("shape-legends-save-$stamp.json") }, Modifier.fillMaxWidth(), kind = ButtonKind.Success, fontSize = 14.sp, glow = false)
                }
                DataCard("Import save", "Loads a backup file. Your current progress is backed up first, just in case.", "M12 15 V3 M7 8 L12 3 L17 8 M4 19 H20", Color(0x4DA78BFA), Color(0xFFA78BFA)) {
                    ZButton("Choose file", { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, Modifier.fillMaxWidth(), fontSize = 14.sp, glow = false)
                }
                DataCard("Reset progress", "Deletes everything on this phone and starts the game from the beginning.", "M4 12 A8 8 0 1 0 7 5.8 M4 4 V9 H9", Color(0x73EF4444), ZunoColors.feedbackDangerSoft) {
                    ZButton("Reset…", { word = ""; dialog = "reset" }, Modifier.fillMaxWidth(), kind = ButtonKind.Danger, fontSize = 14.sp)
                }
            }
            Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 296.dp).fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xE6121933)).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ZIcon(IconPaths.CHECK, 18.dp, stroke = ZunoColors.feedbackSuccessSoft, strokeWidth = 2.4f)
                Text("Your progress saves automatically after every change, on this phone only. Android's own backup can also restore it on a new phone.", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSoft)
            }
        }
        when (dialog) {
            "exported" -> Info("Backup saved", "Your save was written where you chose. Keep it somewhere safe.", ZunoColors.feedbackSuccessSoft) { dialog = "" }
            "exportError" -> Info("Couldn't save the file", "Android didn't let us write there. Try another folder.", ZunoColors.feedbackDangerSoft) { dialog = "" }
            "importError" -> Info("That file can't be used", "It isn't a Shape Legends save, or it is damaged. Nothing was changed.", ZunoColors.feedbackDangerSoft) { dialog = "" }
            "tooNew" -> Info("Update the game first", "This save is from a newer version of Shape Legends. Update the game, then import it again.", ZunoColors.feedbackDangerSoft) { dialog = "" }
            "imported" -> Info("Save loaded", "Welcome back! Your imported progress is now active.", ZunoColors.feedbackSuccessSoft) { dialog = ""; nav.restart() }
            "importConfirm" -> pending?.let { p ->
                ZDialog({ dialog = "" }, width = 420.dp) {
                    Text("Replace your progress?", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ZunoColors.textPrimary)
                    Text("This save is player level ${p.profile.level} with ${p.shapes.size} Shapes. Your current progress is backed up first.", fontFamily = Rubik, fontSize = 13.sp, lineHeight = 19.sp, color = ZunoColors.textSoft)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ZButton("Cancel", { dialog = "" }, Modifier.weight(1f), kind = ButtonKind.Secondary, fontSize = 14.sp)
                        ZButton("Replace", { scope.launch { app.store.replace(p); dialog = "imported" } }, Modifier.weight(1f), fontSize = 14.sp, glow = false)
                    }
                }
            }
            "reset" -> ZDialog({ dialog = "" }, width = 420.dp) {
                Text("Reset all progress?", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ZunoColors.feedbackDangerSoft)
                Text("This deletes every Shape, currency and record on this phone. It cannot be undone unless you exported a backup.", fontFamily = Rubik, fontSize = 13.sp, lineHeight = 19.sp, color = ZunoColors.textSoft)
                Text("Type RESET to confirm", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = ZunoColors.textSecondary)
                val typed = word.trim() == "RESET"
                val fr = RoundedCornerShape(12.dp)
                BasicTextField(word, { word = it.take(10) }, singleLine = true, textStyle = TextStyle(fontFamily = Rubik, fontSize = 16.sp, color = ZunoColors.textPrimary), cursorBrush = SolidColor(ZunoColors.brandEnergy),
                    modifier = Modifier.fillMaxWidth().height(44.dp).clip(fr).background(ZunoColors.surfaceBase).border(2.dp, if (typed) ZunoColors.feedbackDanger else Color.White.copy(alpha = 0.16f), fr).semantics { contentDescription = "Type RESET to confirm" },
                    decorationBox = { inner -> Box(Modifier.fillMaxSize().padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) { inner() } })
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ZButton("Cancel", { dialog = "" }, Modifier.weight(1f), kind = ButtonKind.Secondary, fontSize = 14.sp)
                    ZButton(if (typed) "Reset forever" else "Type RESET first", { scope.launch { app.store.reset(); dialog = "resetDone" } }, Modifier.weight(1f), kind = ButtonKind.Alert, fontSize = 14.sp, glow = false, enabled = typed, onDisabledClick = {})
                }
            }
            "resetDone" -> Info("Progress reset", "Everything was cleared. The game starts again from the beginning.", ZunoColors.textPrimary, "Start again") { dialog = ""; nav.restart() }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.DataCard(title: String, body: String, icon: String, border: Color, iconColor: Color, button: @Composable () -> Unit) {
    val r = RoundedCornerShape(18.dp)
    Column(Modifier.weight(1f).height(220.dp).clip(r).background(ZunoColors.surfaceRaised).border(1.dp, border, r).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ZIcon(icon, 36.dp, stroke = iconColor, strokeWidth = 2f)
        Text(title, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = ZunoColors.textPrimary)
        Text(body, fontFamily = Rubik, fontSize = 12.sp, lineHeight = 17.sp, color = ZunoColors.textSoft)
        Box(Modifier.weight(1f))
        button()
    }
}

@Composable
private fun Info(title: String, text: String, color: Color, ok: String = "Done", onOk: () -> Unit) {
    ZDialog(onOk, width = 420.dp) {
        Text(title, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = color)
        Text(text, fontFamily = Rubik, fontSize = 13.sp, lineHeight = 19.sp, color = ZunoColors.textSoft)
        ZButton(ok, onOk, Modifier.fillMaxWidth(), fontSize = 14.sp, glow = false)
    }
}

/** S94 · About: version, credits, licences, privacy, terms, contact. */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val toast = LocalToaster.current
    var doc by rememberSaveable { mutableIntStateOf(-1) }
    val docs = listOf(
        LegalText.PRIVACY_TITLE to LegalText.PRIVACY + "\n\nNo analytics, no ads, no tracking, no account. The game has no internet permission.",
        LegalText.TERMS_TITLE to LegalText.TERMS,
        "Credits" to "Made by Zunogen.\n\nFonts: Russo One by Jovanny Lemonad and Rubik by Hubert & Fischer, both under the SIL Open Font License 1.1.\nMusic and sound effects: generated from code for this game.\nShapes, arenas and art: generated by the game.",
        "Licences" to "SIL Open Font License 1.1: Russo One, Rubik.\nApache License 2.0: AndroidX, Jetpack Compose, Kotlin and kotlinx libraries.\nFull licence texts ship with the game in the Credits file.",
    )
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(160f, 200f, 280f, 220f, Color(0xFF1E1A52)))) {
        DesignStage {
            ScreenHeader("About", onBack, "Back", top = 10.dp)
            Column(Modifier.offset(24.dp, 64.dp).width(270.dp).height(284.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xE6121933)).border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp)).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ZunogenLogo(Modifier.size(72.dp))
                Text("Shape Legends", style = TextStyle(fontFamily = RussoOne, fontSize = 22.sp, color = ZunoColors.textPrimary))
                Text("Elemental Clash", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 2.sp, color = ZunoColors.brandMint)
                Text("Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                Text("Plays fully offline. No account, no ads, no data collected.", fontFamily = Rubik, fontSize = 12.sp, lineHeight = 17.sp, color = ZunoColors.textSoft, textAlign = TextAlign.Center)
                Box(Modifier.weight(1f))
                Text("© 2027 Zunogen", fontFamily = Rubik, fontSize = 11.sp, color = ZunoColors.textLabel)
            }
            Column(Modifier.align(Alignment.TopEnd).offset((-24).dp, 64.dp).width(466.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                docs.forEachIndexed { i, (t, _) -> AboutRow(t) { doc = i } }
                AboutRow("Contact support", "zunogenofficial@gmail.com") {
                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:zunogenofficial@gmail.com?subject=" + Uri.encode("Shape Legends support (v${BuildConfig.VERSION_NAME})")))
                    runCatching { context.startActivity(intent) }.onFailure { toast.show("No email app found. Write to zunogenofficial@gmail.com.") }
                }
            }
        }
        if (doc >= 0) LegalDialog(docs[doc].first, docs[doc].second) { doc = -1 }
    }
}

@Composable
private fun AboutRow(label: String, sub: String? = null, onClick: () -> Unit) {
    val r = RoundedCornerShape(12.dp)
    Row(Modifier.fillMaxWidth().height(42.dp).clip(r).background(ZunoColors.surfaceRaised).border(1.dp, Color.White.copy(alpha = 0.1f), r).pressable(label = label, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = ZunoColors.textPrimary)
        if (sub != null) Text(sub, fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textLink)
        else ZIcon(IconPaths.NEXT, 14.dp, stroke = ZunoColors.textSecondary, strokeWidth = 2.4f)
    }
}
