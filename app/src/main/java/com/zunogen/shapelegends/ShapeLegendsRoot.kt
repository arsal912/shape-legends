package com.zunogen.shapelegends

import android.app.Activity
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.zunogen.shapelegends.feature.ftue.LoadingScreen
import com.zunogen.shapelegends.feature.ftue.NameScreen
import com.zunogen.shapelegends.feature.ftue.SplashScreen
import com.zunogen.shapelegends.feature.ftue.StarterScreen
import com.zunogen.shapelegends.feature.ftue.WelcomeScreen
import com.zunogen.shapelegends.feature.home.HomeNav
import com.zunogen.shapelegends.feature.home.HomeScreen
import com.zunogen.shapelegends.game.save.SaveState
import com.zunogen.shapelegends.nav.S01Splash
import com.zunogen.shapelegends.nav.S02Loading
import com.zunogen.shapelegends.nav.S03Welcome
import com.zunogen.shapelegends.nav.S04Starter
import com.zunogen.shapelegends.nav.S05Name
import com.zunogen.shapelegends.nav.S06Tutorial
import com.zunogen.shapelegends.nav.S07TutorialDone
import com.zunogen.shapelegends.nav.S10Home
import com.zunogen.shapelegends.nav.S30Battle
import com.zunogen.shapelegends.battle.BattleNav
import com.zunogen.shapelegends.battle.BattleScreen
import com.zunogen.shapelegends.battle.Modes
import com.zunogen.shapelegends.feature.ftue.TutorialDoneScreen
import androidx.navigation.toRoute
import com.zunogen.shapelegends.audio.Cue
import com.zunogen.shapelegends.audio.MusicTrack
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.compose.currentBackStackEntryAsState
import com.zunogen.shapelegends.ui.components.LocalFeedback
import com.zunogen.shapelegends.ui.components.LocalToaster
import com.zunogen.shapelegends.ui.components.Toaster
import com.zunogen.shapelegends.ui.components.ToastHost
import com.zunogen.shapelegends.ui.components.UiFeedback
import com.zunogen.shapelegends.ui.theme.DesignFrame
import com.zunogen.shapelegends.ui.theme.LocalReduceMotion
import com.zunogen.shapelegends.ui.theme.ZunoColors
import com.zunogen.shapelegends.ui.theme.ZunoTheme

/** Where a returning or new player goes after S02, resuming the first-time flow where they left it. */
fun ftueNext(s: SaveState): Any = when {
    !s.ftue.starterChosen -> S03Welcome
    !s.ftue.named -> S05Name
    !s.ftue.tutorialDone && !s.ftue.tutorialSkipped -> S06Tutorial
    "ftue:rewards" !in s.claims -> S07TutorialDone
    else -> S10Home
}

@Composable
fun ShapeLegendsRoot(app: AppContainer, activity: Activity) {
    val settings by app.store.settings.collectAsState()
    // Re-arm the optional reminders whenever their settings are known or change.
    LaunchedEffect(settings.reminders, settings.seasonReminder) { Reminders.sync(app) }
    val toaster = remember { Toaster() }
    val feedback = remember {
        object : UiFeedback {
            override fun tap() { app.audio.play(Cue.UiTap); app.haptics.play(Haptics.Level.Light) }
            override fun confirm() { app.audio.play(Cue.UiConfirm); app.haptics.play(Haptics.Level.Light) }
            override fun claim() { app.audio.play(Cue.Claim); app.haptics.play(Haptics.Level.Medium) }
            override fun error() { app.audio.play(Cue.UiError); app.haptics.play(Haptics.Level.Light) }
            override fun toggle() { app.audio.play(Cue.UiToggle); app.haptics.play(Haptics.Level.Light) }
        }
    }
    ZunoTheme {
        CompositionLocalProvider(
            LocalApp provides app,
            LocalToaster provides toaster,
            LocalFeedback provides feedback,
            LocalReduceMotion provides settings.reduceMotion,
        ) {
            Box(Modifier.fillMaxSize().background(ZunoColors.surfaceBase)) {
                DesignFrame(textScale = if (settings.largerText) 1.2f else 1f) {
                    val nav = rememberNavController()
                    com.zunogen.shapelegends.nav.AppNavGraph(nav, app, activity, toaster)
                    // Music follows the screen: battle tracks in battle, the menu theme elsewhere.
                    val entry by nav.currentBackStackEntryAsState()
                    val route = entry?.destination?.route ?: ""
                    LaunchedEffect(route) {
                        // Battle screens pick their own track; the tutorial plays the battle theme.
                        when {
                            route.isEmpty() || route.contains("S01Splash") -> Unit
                            route.contains("S30Battle") -> Unit
                            route.contains("S06Tutorial") -> app.audio.music(MusicTrack.Battle)
                            else -> app.audio.music(MusicTrack.Menu)
                        }
                    }
                    Box(Modifier.fillMaxSize()) { ToastHost(toaster) }
                }
            }
        }
    }
}

