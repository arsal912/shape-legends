package com.zunogen.shapelegends.feature.ftue

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.LocalApp
import com.zunogen.shapelegends.feature.common.DesignStage
import com.zunogen.shapelegends.feature.common.at
import com.zunogen.shapelegends.feature.common.atRight
import com.zunogen.shapelegends.game.model.Element
import com.zunogen.shapelegends.game.model.Pose
import com.zunogen.shapelegends.game.model.Rarity
import com.zunogen.shapelegends.game.model.ShapeClass
import com.zunogen.shapelegends.game.model.SkillGenerator
import com.zunogen.shapelegends.game.procgen.GenomeGenerator
import com.zunogen.shapelegends.game.save.GameLogic
import com.zunogen.shapelegends.game.save.Starters
import com.zunogen.shapelegends.ui.components.Bar
import com.zunogen.shapelegends.ui.components.ButtonKind
import com.zunogen.shapelegends.ui.components.DesignDecor
import com.zunogen.shapelegends.ui.components.Glow
import com.zunogen.shapelegends.ui.components.IconPart
import com.zunogen.shapelegends.ui.components.IconPaths
import com.zunogen.shapelegends.ui.components.IconSquare
import com.zunogen.shapelegends.ui.components.LocalFeedback
import com.zunogen.shapelegends.ui.components.Tag
import com.zunogen.shapelegends.ui.components.ZButton
import com.zunogen.shapelegends.ui.components.ZDialog
import com.zunogen.shapelegends.ui.components.ZIcon
import com.zunogen.shapelegends.ui.components.pressable
import com.zunogen.shapelegends.ui.components.screenBackground
import com.zunogen.shapelegends.ui.fighter.ShapeFighter
import com.zunogen.shapelegends.ui.theme.RussoOne
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoColors
import kotlinx.coroutines.launch

object LegalText {
    const val PRIVACY_TITLE = "Privacy Policy"
    const val PRIVACY = "Shape Legends works fully offline.\nWe do not collect, store or share any personal data.\nYour progress is saved only on this device. You can export or delete it in Settings › Data."
    const val TERMS_TITLE = "Terms"
    const val TERMS = "Shape Legends is free to play and needs no account.\nAll rewards are earned in the game and have no cash value.\nPlease play fair and have fun."
}

/** S03 · Welcome, with the Terms / Privacy sheet. */
@Composable
fun WelcomeScreen(onPlay: () -> Unit) {
    var doc by rememberSaveable { mutableIntStateOf(0) } // 0 none, 1 privacy, 2 terms
    val l = remember { GenomeGenerator.generate(2401, Element.Water, ShapeClass.Guardian, Rarity.Epic) }
    val c = remember { GenomeGenerator.generate(2012, Element.Fire, ShapeClass.Blitz, Rarity.Epic) }
    val r = remember { GenomeGenerator.generate(2402, Element.Air, ShapeClass.Mystic, Rarity.Epic) }
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(200f, 200f, 260f, 220f, Color(0xFF2A2166)))) {
        DesignStage {
            DesignDecor(center = false, parts = listOf(
                IconPart("M30 314 A170 22 0 1 0 370 314 A170 22 0 1 0 30 314 Z", fill = ZunoColors.surfaceRaised),
                IconPart("M30 310 A170 22 0 1 0 370 310 A170 22 0 1 0 30 310 Z", stroke = Color(0xFF5EEAD4), strokeWidth = 2f, alpha = 0.45f),
            ))
            ShapeFighter(l, 120.dp, Modifier.at(40.dp, 150.dp), animate = true)
            ShapeFighter(r, 120.dp, Modifier.at(240.dp, 150.dp), flip = true, animate = true)
            ShapeFighter(c, 170.dp, Modifier.at(115.dp, 140.dp), pose = Pose.Victory, animate = true)
            Column(atRight(24.dp, 28.dp).width(356.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Welcome to Shape Legends", style = TextStyle(fontFamily = RussoOne, fontSize = 26.sp, lineHeight = 30.sp, color = ZunoColors.textPrimary))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Point("Collect endless fighters made of shapes", Color(0xFF2E2A7A), Color(0xFFC4B5FD), IconPaths.GRID)
                    Point("Fast 1v1 battles with tag-team swaps", Color(0xFF3A1A14), Color(0xFFFF8A4C), IconPaths.SWORD)
                    Point("Play offline. No account, no sign-in.", Color(0xFF0E3A44), Color(0xFF5EEAD4), IconPaths.CHECK)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("By playing you agree to the ", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                    Text("Terms", Modifier.pressable(label = "Open Terms") { doc = 2 }.padding(vertical = 8.dp), fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textLink, textDecoration = TextDecoration.Underline)
                    Text(" and ", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                    Text("Privacy Policy", Modifier.pressable(label = "Open Privacy Policy") { doc = 1 }.padding(vertical = 8.dp), fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textLink, textDecoration = TextDecoration.Underline)
                    Text(".", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                }
                ZButton("PLAY", onPlay, Modifier.fillMaxWidth(), height = 52.dp, radius = 16.dp, fontSize = 20.sp, display = true)
            }
        }
        if (doc != 0) LegalDialog(if (doc == 1) LegalText.PRIVACY_TITLE else LegalText.TERMS_TITLE, if (doc == 1) LegalText.PRIVACY else LegalText.TERMS) { doc = 0 }
    }
}

@Composable
fun LegalDialog(title: String, text: String, onClose: () -> Unit) {
    ZDialog(onClose, width = 480.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ZunoColors.textPrimary)
            IconSquare(IconPaths.CLOSE, "Close", onClose, radius = 12.dp, background = ZunoColors.surfaceRaised2, iconSize = 18.dp, strokeWidth = 2.2f)
        }
        Text(text, fontFamily = Rubik, fontSize = 13.sp, lineHeight = 20.sp, color = ZunoColors.textSoft)
        Text("You can read it again any time in Settings › About.", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textLabel)
    }
}

@Composable
private fun Point(text: String, bg: Color, stroke: Color, icon: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(bg), contentAlignment = Alignment.Center) { ZIcon(icon, 20.dp, stroke = stroke) }
        Text(text, fontFamily = Rubik, fontSize = 14.sp, lineHeight = 19.sp, color = ZunoColors.textPrimary)
    }
}

private val STARTER_COLOR = listOf(Color(0xFFFF8A4C), Color(0xFF5AA9FF), Color(0xFF5EEAD4))

/** S04 · Choose your first Shape. */
@Composable
fun StarterScreen(onChosen: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var pick by rememberSaveable { mutableIntStateOf(0) }
    val genomes = remember { Starters.ALL.map { it.genome } }
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(400f, 180f, 420f, 200f, Color(0xFF1E1A52)))) {
        DesignStage {
            Row(Modifier.at(36.dp, 12.dp).height(40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Choose your first Shape", style = TextStyle(fontFamily = RussoOne, fontSize = 22.sp, lineHeight = 28.sp, color = ZunoColors.textPrimary))
                Text("You will collect many more. Pick the style you like.", fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSecondary)
            }
            Row(Modifier.padding(horizontal = 36.dp).at(0.dp, 58.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Starters.ALL.forEachIndexed { i, s ->
                    val on = i == pick
                    val g = genomes[i]
                    val color = STARTER_COLOR[i]
                    val shape = RoundedCornerShape(18.dp)
                    Column(
                        Modifier.weight(1f).height(242.dp)
                            .let { if (on) it.shadow(18.dp, shape, ambientColor = ZunoColors.brandEnergy, spotColor = ZunoColors.brandEnergy) else it }
                            .clip(shape)
                            .background(if (on) Brush.verticalGradient(listOf(Color(0xFF1E2A5A), ZunoColors.surfaceRaised)) else Brush.verticalGradient(listOf(ZunoColors.surfaceRaised, ZunoColors.surfaceRaised)))
                            .border(2.dp, if (on) ZunoColors.brandEnergy else ZunoColors.lineDefault, shape)
                            .semantics { selected = on; contentDescription = "${s.element.label} ${s.shapeClass.label}, ${s.style}" + if (on) ", selected" else "" }
                            .pressable(role = Role.RadioButton) { pick = i }
                            .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        ShapeFighter(g, 84.dp, animate = on)
                        Text(g.name, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 24.sp, color = ZunoColors.textPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Tag(s.element.label, color)
                            Tag("${s.shapeClass.label} · ${s.style}", ZunoColors.surfaceRaised2, ZunoColors.textPrimary, border = Color.White.copy(alpha = 0.16f), weight = FontWeight.SemiBold)
                        }
                        Column(Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            listOf("HP" to s.hp, "ATK" to s.atk, "SPD" to s.spd).forEach { (k, v) ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(k, Modifier.width(30.dp), fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 13.sp, color = ZunoColors.textSecondary)
                                    Bar(v / 100f, color, Modifier.weight(1f))
                                }
                            }
                        }
                        val ult = remember(g) { SkillGenerator.generate(g).ultimate.name }
                        Text(
                            buildAnnotatedString {
                                append("Ultimate: ")
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = color)) { append(ult) }
                            },
                            Modifier.fillMaxWidth().padding(top = 4.dp), fontFamily = Rubik, fontSize = 12.sp, lineHeight = 15.sp, color = ZunoColors.textSoft, maxLines = 1,
                        )
                    }
                }
            }
            // Selected check marks sit on the card corners.
            Row(Modifier.padding(horizontal = 36.dp).at(0.dp, 66.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(3) { i ->
                    Box(Modifier.weight(1f).padding(end = 8.dp), contentAlignment = Alignment.TopEnd) {
                        if (i == pick) Box(Modifier.size(24.dp).clip(RoundedCornerShape(999.dp)).background(ZunoColors.brandCyan), contentAlignment = Alignment.Center) {
                            ZIcon(IconPaths.CHECK, 14.dp, stroke = ZunoColors.surfaceBase, strokeWidth = 3f)
                        }
                    }
                }
            }
            val s = Starters.ALL[pick]
            ZButton(
                "Choose ${s.element.label} ${s.shapeClass.label}",
                {
                    scope.launch {
                        app.store.update { GameLogic.chooseStarter(it, pick, app.time.now()) }
                        onChosen()
                    }
                },
                Modifier.align(Alignment.TopCenter).padding(top = 308.dp).width(280.dp),
            )
        }
    }
}

/** S05 · Name your hero. */
@Composable
fun NameScreen(onDone: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val fx = LocalFeedback.current
    val focus = LocalFocusManager.current
    val state = com.zunogen.shapelegends.feature.common.saveState()
    val leader = state?.leader?.genome ?: Starters.ALL[0].genome
    var name by rememberSaveable { androidx.compose.runtime.mutableStateOf(state?.profile?.name?.ifEmpty { null } ?: "Nova") }
    var ideaRound by rememberSaveable { mutableIntStateOf(0) }
    val check = GameLogic.checkName(name)
    val msg = when (check) {
        GameLogic.NameCheck.Ok -> "Looks great!"
        GameLogic.NameCheck.TooShort -> "At least 3 characters"
        GameLogic.NameCheck.TooLong -> "12 characters at most"
        GameLogic.NameCheck.BadChars -> "Letters, numbers and spaces only"
        GameLogic.NameCheck.Blocked -> "Please choose a different name"
    }
    val ok = check.ok
    val msgColor = if (ok) ZunoColors.feedbackSuccessSoft else ZunoColors.feedbackDangerSoft
    fun finish(n: String?) = scope.launch { app.store.update { GameLogic.setName(it, n) }; onDone() }
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(180f, 200f, 240f, 220f, Color(0xFF3A1A3A)))) {
        DesignStage {
            DesignDecor(center = false, parts = listOf(
                IconPart("M60 300 A120 20 0 1 0 300 300 A120 20 0 1 0 60 300 Z", fill = ZunoColors.surfaceRaised),
                IconPart("M60 296 A120 20 0 1 0 300 296 A120 20 0 1 0 60 296 Z", stroke = Color(0xFFFF8A4C), strokeWidth = 2f, alpha = 0.5f),
            ))
            ShapeFighter(leader, 170.dp, Modifier.at(95.dp, 110.dp), pose = Pose.Victory, animate = true)
            Column(Modifier.at(24.dp, 20.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("YOUR FIRST SHAPE", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 2.sp, color = Color(0xFFFFB48F))
                Text(leader.name, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, color = ZunoColors.textPrimary)
            }
            val shape = RoundedCornerShape(20.dp)
            Column(
                atRight(24.dp, 24.dp).width(416.dp).clip(shape).background(ZunoColors.surfaceRaised).border(1.dp, Color.White.copy(alpha = 0.10f), shape)
                    .padding(horizontal = 22.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Name your hero", style = TextStyle(fontFamily = RussoOne, fontSize = 24.sp, lineHeight = 28.sp, color = ZunoColors.textPrimary))
                Text("Shown on your profile. You can change it later in Profile.", fontFamily = Rubik, fontSize = 13.sp, lineHeight = 18.sp, color = ZunoColors.textSecondary)
                Text("HERO NAME", Modifier.padding(top = 4.dp), fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 2.sp, color = ZunoColors.textLabel)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val fieldShape = RoundedCornerShape(12.dp)
                    BasicTextField(
                        value = name, onValueChange = { name = it.take(20) }, singleLine = true,
                        textStyle = TextStyle(fontFamily = RussoOne, fontSize = 20.sp, color = ZunoColors.textPrimary),
                        cursorBrush = SolidColor(ZunoColors.brandEnergy),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                        modifier = Modifier.weight(1f).height(48.dp).clip(fieldShape).background(ZunoColors.surfaceBase)
                            .border(2.dp, if (ok) Color(0x994ADE80) else Color(0xCCFCA5A5), fieldShape)
                            .semantics { contentDescription = "Hero name" },
                        decorationBox = { inner -> Box(Modifier.fillMaxSize().padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) { inner() } },
                    )
                    IconSquare(com.zunogen.shapelegends.ui.components.DiceIcon, "Random name", {
                        name = GameLogic.NAME_IDEAS[(System.nanoTime() % GameLogic.NAME_IDEAS.size).toInt().let { if (it < 0) -it else it }]
                        ideaRound++
                    }, size = 48.dp, iconSize = 24.dp, radius = 12.dp, background = ZunoColors.surfaceRaised2)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ZIcon(if (ok) IconPaths.CHECK else IconPaths.ALERT, 16.dp, stroke = msgColor, strokeWidth = 2.6f)
                    Text(msg, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = msgColor)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Ideas:", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                    repeat(3) { k ->
                        val idea = GameLogic.NAME_IDEAS[(ideaRound * 3 + k) % GameLogic.NAME_IDEAS.size]
                        val pill = RoundedCornerShape(999.dp)
                        Box(
                            Modifier.height(32.dp).clip(pill).background(ZunoColors.surfaceBase).border(1.dp, Color.White.copy(alpha = 0.16f), pill)
                                .pressable(label = "Use name $idea") { name = idea }.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text(idea, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ZunoColors.textSoft) }
                    }
                }
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ZButton("Skip", { finish(null) }, Modifier.width(120.dp), kind = ButtonKind.Secondary, height = 48.dp, fontSize = 14.sp)
                    ZButton("Continue", { focus.clearFocus(); finish(name) }, Modifier.weight(1f), height = 48.dp, enabled = ok, onDisabledClick = { fx.error() }, glow = false)
                }
            }
        }
    }
}
