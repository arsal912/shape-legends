package com.zunogen.shapelegends.battle

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zunogen.shapelegends.Haptics
import com.zunogen.shapelegends.audio.Cue
import com.zunogen.shapelegends.audio.MusicTrack
import com.zunogen.shapelegends.LocalApp
import com.zunogen.shapelegends.data.GraphicsQuality
import com.zunogen.shapelegends.feature.common.Derived
import com.zunogen.shapelegends.game.engine.EventType
import com.zunogen.shapelegends.game.engine.Outcome
import com.zunogen.shapelegends.game.save.GameLogic
import com.zunogen.shapelegends.game.save.Results
import com.zunogen.shapelegends.game.util.localDay
import com.zunogen.shapelegends.game.util.weekKey
import com.zunogen.shapelegends.ui.components.ButtonKind
import com.zunogen.shapelegends.ui.components.LocalToaster
import com.zunogen.shapelegends.game.save.ArenaLogic
import com.zunogen.shapelegends.game.save.ChallengeLogic
import com.zunogen.shapelegends.game.save.SaveState
import com.zunogen.shapelegends.game.save.TowerLogic
import com.zunogen.shapelegends.game.util.localDay
import com.zunogen.shapelegends.game.util.weekKey
import com.zunogen.shapelegends.feature.settings.ControlsEditorScreen
import com.zunogen.shapelegends.feature.settings.HowToPlayScreen
import com.zunogen.shapelegends.feature.settings.SettingsNav
import com.zunogen.shapelegends.feature.settings.SettingsScreen
import com.zunogen.shapelegends.ui.components.ZButton
import com.zunogen.shapelegends.ui.components.ZDialog
import com.zunogen.shapelegends.ui.theme.LocalFrameSize
import com.zunogen.shapelegends.ui.theme.RussoOne
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

interface BattleNav {
    fun results(outcome: String, timeUp: Boolean)
    fun replay()
    fun home()
    fun settings()
    fun tutorialDone()
}

/** S30 · Battle (also hosts S06 · Tutorial). */
@Composable
fun BattleScreen(mode: String, key: String, nav: BattleNav) {
    val app = LocalApp.current
    val context = LocalContext.current
    val settings by app.store.settings.collectAsState()
    val toaster = LocalToaster.current
    val scope = rememberCoroutineScope()
    var session by remember { mutableStateOf<BattleSession?>(null) }

    LaunchedEffect(mode, key) {
        // Refuse a battle that can no longer be built (a floor already climbed, a challenge that ended at midnight).
        if (runCatching { BattlePlans.build(app, app.store.current, mode, key, 0) }.isFailure) {
            toaster.show("That battle is no longer available.")
            nav.home()
            return@LaunchedEffect
        }
        var id = 0L
        var refused = false
        if (mode != Modes.TRAINING) app.store.update { s ->
            var x = GameLogic.resolveAbandoned(s, app.balance, app.time.now())
            if (mode == Modes.ARENA) {
                // The ticket is spent as the fight starts; quitting still costs the rating.
                val day = app.time.localDay()
                val opp = ArenaLogic.opponents(x, day, app.balance)[key.toInt().coerceIn(0, 2)]
                x = ArenaLogic.start(x, opp, day, app.balance) ?: run { refused = true; return@update x }
            }
            val (y, bid) = GameLogic.startBattle(x, mode, key, app.time.now())
            id = bid; y
        }
        if (refused) { toaster.show("No Arena Tickets left. They refill tomorrow."); nav.home(); return@LaunchedEffect }
        val s = app.store.current
        val plan = BattlePlans.build(app, s, mode, key, BattlePlans.newSeed(s, id))
        val q = when (settings.graphics) { GraphicsQuality.Low -> 0; GraphicsQuality.Medium -> 1; GraphicsQuality.High -> 2; GraphicsQuality.Auto -> when (settings.resolvedGraphics) { GraphicsQuality.Low -> 0; GraphicsQuality.High -> 2; else -> 1 } }
        val lightSwings = IntArray(2)
        val fx = object : BattleFx {
            // Each fighter shouts at its own pitch: bigger bodies sound deeper, the seed adds variety.
            fun voicePitch(side: Int): Float {
                val g = session?.battle?.sides?.getOrNull(side)?.let { it.fighters.getOrNull(it.active)?.genome } ?: return 1f
                val base = 0.88f + ((g.seed ushr 5) % 32) / 100f
                return (base * (1.06f - (g.size.toFloat() - 0.9f) * 1.1f)).coerceIn(0.72f, 1.32f)
            }
            override fun onEvent(type: EventType, side: Int, amount: Long, element: Int, extra: Int, pan: Float) {
                val a = app.audio
                when (type) {
                    EventType.Attack -> if (extra == 1) a.play(Cue.VoHeavy, voicePitch(side), pan) else if (++lightSwings[side and 1] % 3 == 0) a.play(Cue.VoAttack, voicePitch(side), pan)
                    EventType.Hit -> if (extra >= 4) a.play(Cue.VoHurt, voicePitch(1 - side), -pan)
                    EventType.Crit, EventType.UltimateHit -> a.play(Cue.VoHurt, voicePitch(1 - side), -pan)
                    EventType.Ko -> a.play(Cue.VoKo, voicePitch(side), pan)
                    EventType.UltimateStart -> a.play(Cue.VoUlt, voicePitch(side))
                    else -> Unit
                }
                when (type) {
                    EventType.Attack -> a.play(if (extra == 1) Cue.SwingHeavy else Cue.SwingLight, pitch = 0.95f + (amount % 7) * 0.02f, pan = pan)
                    EventType.Hit -> a.play(if (extra >= 4) Cue.HitHeavy else Cue.HitLight, pitch = 0.92f + (extra % 5) * 0.04f, pan = pan)
                    EventType.Crit, EventType.Counter -> a.play(Cue.HitCrit, pan = pan)
                    EventType.UltimateHit -> a.play(Cue.UltHit, pan = pan)
                    EventType.Blocked -> a.play(Cue.Block, pan = pan)
                    EventType.PerfectGuard -> a.play(Cue.PerfectGuard, pan = pan)
                    EventType.Ko -> a.play(Cue.Ko, pan = pan)
                    EventType.Skill -> a.play(Cue.skill(element), pan = pan)
                    EventType.UltimateStart -> { a.play(Cue.UltCharge); a.duckMusic(true); scope.launch { delay(1300); a.duckMusic(false) } }
                    EventType.Tag -> a.play(Cue.Tag, pan = pan)
                    EventType.Projectile -> a.play(Cue.Projectile, pan = pan)
                    EventType.Jump -> a.play(Cue.Jump, pan = pan)
                    EventType.Land -> a.play(Cue.Land, pan = pan, gain = 0.6f)
                    EventType.Dash -> a.play(Cue.Dash, pan = pan)
                    EventType.Heal -> a.play(Cue.Heal, pan = pan)
                    EventType.Shield -> a.play(Cue.Shield, pan = pan)
                    EventType.Status -> a.play(Cue.Status, pan = pan)
                    EventType.TimeUp -> a.play(Cue.TimeUp)
                    else -> Unit
                }
                when (type) {
                    EventType.Ko, EventType.UltimateStart -> app.haptics.play(Haptics.Level.Heavy)
                    EventType.PerfectGuard -> app.haptics.play(Haptics.Level.Medium)
                    EventType.Hit, EventType.Crit -> if (side == 0) app.haptics.play(Haptics.Level.Light)
                    EventType.Blocked -> if (side == 1) app.haptics.play(Haptics.Level.Medium)
                    else -> Unit
                }
            }
        }
        session = BattleSession(plan, id, context.applicationContext, app.balance, RenderOptions(q, settings.screenShake, settings.reduceMotion, settings.damageNumbers, settings.colorblind), settings.fps, fx)
        if (settings.fastCleared && plan.mode == Modes.CAMPAIGN && plan.firstClear == null) session?.playback = 1.5
        app.audio.music(if (plan.stage?.boss == true) MusicTrack.Boss else MusicTrack.Battle)
    }
    val sess = session ?: run { Box(Modifier.fillMaxSize().background(ZunoColors.surfaceNight)); return }

    var paused by remember { mutableStateOf(false) }
    var ended by remember { mutableStateOf<Outcome?>(null) }
    var timeUp by remember { mutableStateOf(false) }
    var ultOn by remember { mutableStateOf(-1) }
    var quitAsk by remember { mutableStateOf(false) }
    // Settings open on top of the paused battle; leaving the screen would end the fight.
    var overlay by remember { mutableStateOf("") }

    fun setPaused(p: Boolean) { paused = p; sess.paused = p || ended != null }
    BackHandler(ended == null) { if (sess.plan.isTutorial) Unit else setPaused(true) }
    // Pause when the app goes to the background.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, sess) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_PAUSE && ended == null && !sess.plan.isTutorial) setPaused(true) }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs); sess.paused = true; sess.release() }
    }
    // Watch for the end of the battle and the Ultimate cinematic.
    LaunchedEffect(sess) {
        var lastTick = -1
        val f = HudFrame()
        while (true) {
            withFrameNanos { }
            sess.readHud(f)
            ultOn = if (f.freeze > 0) f.freezeSide else -1
            if (f.timer in 1..10 && f.timer != lastTick && sess.plan.setup.timeLimit > 0) { lastTick = f.timer; app.audio.play(Cue.Tick) }
            if (f.outcome != Outcome.None && ended == null) {
                timeUp = sess.battle.limitTicks > 0 && sess.battle.tick >= sess.battle.limitTicks
                delay(1400)
                val st = sess.battle.stats()
                val plan = sess.plan
                val b = app.balance
                val season = Derived.season(app, app.store.current)
                val stars = Results.stars(plan.goals, st).count { it }
                val day = app.time.localDay(); val week = app.time.weekKey()
                val doubled = app.store.current.doubleCoinsUntil > app.time.now()
                val reward = if (doubled) plan.reward.copy(coins = plan.reward.coins * 2) else plan.reward
                val now = app.time.now()
                val onWin: (SaveState) -> SaveState
                val onLoss: (SaveState) -> SaveState
                when (plan.mode) {
                    Modes.CAMPAIGN -> {
                        val idx = plan.key.toLong()
                        onWin = { Results.campaignWin(it, idx, stars, plan.stage?.boss == true, day, week) }
                        onLoss = { Results.campaignLoss(it, idx) }
                    }
                    Modes.TOWER -> { val floor = plan.key.toLong(); onWin = { TowerLogic.win(it, floor, day, week) }; onLoss = { it } }
                    Modes.ARENA -> { onWin = { ArenaLogic.finish(it, true, now, b, day, week) }; onLoss = { ArenaLogic.finish(it, false, now, b, day, week) } }
                    Modes.CHALLENGE -> { val c = plan.challenge!!; onWin = { ChallengeLogic.win(it, c, st.seconds, day, week, b) }; onLoss = { it } }
                    else -> { onWin = { it }; onLoss = { it } }
                }
                if (plan.counts) app.store.claim("battle:${sess.battleId}") { s ->
                    Results.finishBattle(
                        s, b, plan.mode, plan.key, sess.battleId, st, plan.goals, reward, plan.firstClear, season.element, day, week,
                        onWin = onWin, onLoss = onLoss,
                        title = if (plan.mode == Modes.ARENA) "vs ${plan.arena?.name}" else plan.title, enemies = plan.setup.enemy.map { it.genome },
                    )
                }
                sess.resultApplied = true
                app.audio.music(null)
                app.audio.play(if (f.outcome == Outcome.Win) Cue.JingleVictory else Cue.JingleDefeat)
                if (f.outcome == Outcome.Win) app.audio.play(Cue.VoVictory, sess.battle.sides[0].let { sd -> sd.fighters[sd.active].genome }.let { 0.9f + ((it.seed ushr 5) % 32) / 100f })
                ended = f.outcome
                sess.paused = true
                break
            }
        }
    }

    Box(Modifier.fillMaxSize().background(ZunoColors.surfaceNight)) {
        AndroidView(factory = { ctx -> BattleSurface(ctx, sess) }, modifier = Modifier.fillMaxSize())
        BoxWithConstraints(Modifier.fillMaxSize().padding(com.zunogen.shapelegends.ui.theme.LocalSafePadding.current)) {
            val frameW = LocalFrameSize.current.width
            if (ended == null) {
                BattleHud(
                    sess, frameW, settings.controls, settings.controlsOpacity, settings.leftHanded, settings.floatingStick, settings.buttonScale,
                    onPause = { if (!sess.plan.isTutorial) setPaused(true) },
                    onModifierInfo = { toaster.show(it) },
                    onTagCooldown = { toaster.show("Tag in ${it}s") },
                )
            }
            if (ultOn >= 0) {
                val f = sess.battle.sides[ultOn].f
                UltimateCutIn(f.genome, f.setup.skin, f.ult.name)
            }
            if (sess.plan.isTraining && ended == null) TrainingOverlay(sess, paused, onExit = { nav.home() })
            if (sess.plan.isTutorial) TutorialOverlay(sess, onDone = { skipped ->
                scope.launch {
                    app.store.update { s -> GameLogic.finishTutorial(s.copy(pendingBattle = null), skipped) }
                    nav.tutorialDone()
                }
            })
        }
        // Full-bleed, outside the safe-area padding, like every other screen.
        if (paused && ended == null) PauseDialog(
            onResume = { setPaused(false) },
            onRestart = {
                // Training just resets; a real battle counts the abandoned one as a loss and starts over.
                if (sess.plan.isTraining) { sess.battle.trainer.resetRequested = true; setPaused(false) }
                else scope.launch { app.store.update { GameLogic.resolveAbandoned(it, app.balance, app.time.now()) }; nav.replay() }
            },
            onSettings = { overlay = "settings" },
            onQuit = { if (sess.plan.isTraining) nav.home() else quitAsk = true },
            training = sess.plan.isTraining,
        )
        if (quitAsk) ZDialog({ quitAsk = false }, width = 340.dp) {
            Text("Quit this battle?", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ZunoColors.textPrimary)
            Text("It counts as a loss and gives no rewards.", fontFamily = Rubik, fontSize = 13.sp, color = ZunoColors.textSoft)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ZButton("Keep fighting", { quitAsk = false }, Modifier.weight(1f), fontSize = 14.sp, glow = false)
                ZButton("Quit", { scope.launch { app.store.update { GameLogic.resolveAbandoned(it, app.balance, app.time.now()) }; nav.home() } }, Modifier.weight(1f), kind = ButtonKind.Danger, fontSize = 14.sp)
            }
        }
        ended?.let { o ->
            EndOverlay(
                o, timeUp, sess.plan.title,
                // Replays make sense for campaign stages and for retrying a lost floor or challenge; never for Arena.
                onReplay = when {
                    sess.plan.mode == Modes.CAMPAIGN -> ({ nav.replay() })
                    o != Outcome.Win && (sess.plan.mode == Modes.TOWER || sess.plan.mode == Modes.CHALLENGE) -> ({ nav.replay() })
                    else -> null
                },
                onResults = { nav.results(if (o == Outcome.Win) "win" else if (o == Outcome.Draw) "draw" else "loss", timeUp) },
            )
        }
        if (overlay.isNotEmpty()) {
            BackHandler { overlay = if (overlay == "settings") "" else "settings" }
            Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) {}) {
                when (overlay) {
                    "controls" -> ControlsEditorScreen { overlay = "settings" }
                    "howto" -> HowToPlayScreen(onBack = { overlay = "settings" }, onReplayTutorial = { toaster.show("Replay the tutorial from Settings on the Home screen.") })
                    else -> SettingsScreen(object : SettingsNav {
                        override fun back() { overlay = "" }
                        override fun controls() { overlay = "controls" }
                        override fun howToPlay() { overlay = "howto" }
                        override fun data() = toaster.show("Save data options are in Settings on the Home screen.")
                        override fun about() = toaster.show("About is in Settings on the Home screen.")
                        override fun restart() = Unit
                    })
                }
            }
        }
    }
}

@Composable
private fun PauseDialog(onResume: () -> Unit, onRestart: () -> Unit, onSettings: () -> Unit, onQuit: () -> Unit, training: Boolean = false) {
    ZDialog(null, width = 300.dp, scrim = Color(0xC7050814)) {
        Text("PAUSED", Modifier.fillMaxWidth().padding(bottom = 4.dp), style = TextStyle(fontFamily = RussoOne, fontSize = 24.sp, color = ZunoColors.textPrimary, textAlign = TextAlign.Center))
        ZButton("Resume", onResume, Modifier.fillMaxWidth(), glow = false)
        ZButton(if (training) "Reset position" else "Restart battle", onRestart, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary, fontSize = 14.sp)
        ZButton("Settings", onSettings, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary, fontSize = 14.sp)
        ZButton(if (training) "Exit training" else "Quit to Home", onQuit, Modifier.fillMaxWidth(), kind = ButtonKind.Danger, fontSize = 14.sp)
    }
}

@Composable
private fun EndOverlay(o: Outcome, timeUp: Boolean, title: String, onReplay: (() -> Unit)?, onResults: () -> Unit) {
    val stamp = remember { Animatable(1.6f) }
    LaunchedEffect(Unit) { stamp.animateTo(1f, tween(350, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))) }
    val won = o == Outcome.Win
    Box(Modifier.fillMaxSize().background(if (won) Color(0xB3050814) else Color(0xC7050814)).clickable(remember { MutableInteractionSource() }, null) {}, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val text = when {
                won -> if (timeUp) "TIME!" else "K.O.!"
                o == Outcome.Draw -> "DRAW"
                else -> if (timeUp) "TIME UP" else "DEFEATED"
            }
            Text(
                text, Modifier.graphicsLayer { scaleX = stamp.value; scaleY = stamp.value },
                style = TextStyle(
                    fontFamily = RussoOne, fontSize = if (won) 72.sp else 52.sp, lineHeight = if (won) 76.sp else 56.sp,
                    color = if (won) ZunoColors.feedbackReward else ZunoColors.feedbackDangerSoft,
                    shadow = Shadow(if (won) Color(0xFF7A4E00) else Color(0xFF5C1608), Offset(0f, 8f), 0f),
                ),
            )
            Text(
                if (won) "$title cleared" else "Tip: tap Guard just before a hit for a Perfect Guard and +15 Energy.",
                fontFamily = Rubik, fontWeight = if (won) FontWeight.SemiBold else FontWeight.Normal, fontSize = if (won) 15.sp else 14.sp, color = ZunoColors.textPrimary,
            )
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (onReplay != null) ZButton(if (won) "Replay" else "Retry now", onReplay, Modifier.width(140.dp), kind = ButtonKind.Secondary, fontSize = 14.sp)
                ZButton("See results", onResults, Modifier.width(180.dp), fontSize = 14.sp, glow = false)
            }
        }
    }
}

/** S06 · Six coach-mark steps over a live battle against the Training Dummy. */
@Composable
private fun TutorialOverlay(sess: BattleSession, onDone: (skipped: Boolean) -> Unit) {
    class Step(val key: Int, val title: String, val body: String, val cx: Float, val cy: Float, val r: Float, val left: Float, val top: Float, val right: Boolean)
    val steps = remember {
        listOf(
            Step(-1, "Move", "Drag the stick to walk. Push up to jump. Double-tap a direction to dash.", 80f, 284f, 62f, 160f, 160f, false),
            Step(InputLatch.ATTACK, "Attack", "Tap Attack again and again to chain a 4-hit combo. The 4th hit knocks down.", 720f, 296f, 50f, 300f, 150f, true),
            Step(-2, "Guard", "Hold Guard to block. Tap it just before a hit for a Perfect Guard and +15 Energy.", 632f, 318f, 38f, 300f, 160f, true),
            Step(InputLatch.SKILL1, "Skills", "Skills hit hard, then need a few seconds to recharge. Watch the ring fill back up.", 612f, 244f, 38f, 290f, 130f, true),
            Step(InputLatch.ULT, "Ultimate", "Every hit fills Energy. When the ring glows, unleash your Ultimate.", 738f, 210f, 44f, 340f, 70f, true),
            Step(InputLatch.TAG, "Tag team", "Tap a teammate to swap them in. They enter with a free strike. Tag has an 8 s cooldown.", 46f, 94f, 30f, 100f, 130f, false),
        )
    }
    var step by remember { mutableIntStateOf(0) }
    var skipping by remember { mutableStateOf(false) }
    val s = steps[step]
    val frameW = LocalFrameSize.current.width.value
    val extra = (frameW - 800f).coerceAtLeast(0f)
    val cx = if (s.right) s.cx + extra else s.cx
    LaunchedEffect(step) {
        if (steps[step].key == InputLatch.ULT) sess.fillEnergy = true
        sess.latch.listener = { bit -> if (bit == steps[step].key && step < steps.lastIndex) step++ }
    }
    // Movement and guard are held inputs, so watch the latch values instead of presses.
    LaunchedEffect(step) {
        while (true) {
            delay(100)
            if (step == 0 && sess.latch.moveX != 0) { delay(500); step = 1; break }
            if (step == 2 && sess.latch.guard) { delay(400); step = 3; break }
        }
    }
    val pulse = rememberInfiniteTransition(label = "spot").animateFloat(0f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Restart), label = "s").value
    Box(Modifier.fillMaxSize()) {
        // The dim reaches past the safe-area padding (under a cutout too); the spotlight stays in HUD coordinates.
        val safe = com.zunogen.shapelegends.ui.theme.LocalSafePadding.current
        val dir = androidx.compose.ui.platform.LocalLayoutDirection.current
        Canvas(
            Modifier.fillMaxSize()
                .layout { m, c ->
                    val l = safe.calculateLeftPadding(dir).roundToPx(); val r = safe.calculateRightPadding(dir).roundToPx()
                    val t = safe.calculateTopPadding().roundToPx(); val btm = safe.calculateBottomPadding().roundToPx()
                    val w = c.maxWidth + l + r; val h = c.maxHeight + t + btm
                    val pl = m.measure(androidx.compose.ui.unit.Constraints.fixed(w, h))
                    layout(c.maxWidth, c.maxHeight) { pl.place(-l, -t) }
                }
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
        ) {
            val d = density
            val ox = safe.calculateLeftPadding(dir).toPx(); val oy = safe.calculateTopPadding().toPx()
            val c0 = Offset(cx * d + ox, s.cy * d + oy)
            drawRect(Color(0xBD050814))
            drawCircle(Color.Black, s.r * d, c0, blendMode = BlendMode.Clear)
            drawCircle(Color(0xFF22D3EE), s.r * d, c0, style = Stroke(3 * d))
            drawCircle(Color(0xFF22D3EE).copy(alpha = 0.8f * (1 - pulse)), (s.r + 14 * pulse) * d, c0, style = Stroke(3 * d))
        }
        val shape = RoundedCornerShape(16.dp)
        Column(
            Modifier.offset((if (s.right) s.left + extra / 2 else s.left).dp, s.top.dp).width(280.dp).background(ZunoColors.surfaceRaised, shape)
                .border(1.dp, Color(0x9922D3EE), shape).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(s.title, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = ZunoColors.textPrimary)
                Text("Step ${step + 1} of 6", fontFamily = Rubik, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = ZunoColors.brandEnergy)
            }
            Text(s.body, fontFamily = Rubik, fontSize = 13.sp, lineHeight = 19.sp, color = ZunoColors.textSoft)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Or tap the glowing control", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textLabel)
                if (step < steps.lastIndex) ZButton("Next", { step++ }, height = 40.dp, radius = 12.dp, fontSize = 14.sp, glow = false)
                else ZButton("Finish", { onDone(false) }, height = 40.dp, radius = 12.dp, fontSize = 14.sp, glow = false)
            }
        }
        ZButton("Skip tutorial", { skipping = true }, Modifier.align(Alignment.TopCenter).padding(top = 12.dp).width(120.dp), kind = ButtonKind.Secondary, fontSize = 13.sp)
        if (skipping) ZDialog({ skipping = false }, width = 360.dp) {
            Text("Skip the tutorial?", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ZunoColors.textPrimary)
            Text("You still get the starter rewards. Replay it any time from Settings › How to play.", fontFamily = Rubik, fontSize = 13.sp, lineHeight = 19.sp, color = ZunoColors.textSoft)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ZButton("Keep learning", { skipping = false }, Modifier.weight(1f), fontSize = 14.sp, glow = false)
                ZButton("Skip", { onDone(true) }, Modifier.weight(1f), kind = ButtonKind.Secondary, fontSize = 14.sp)
            }
        }
    }
}

