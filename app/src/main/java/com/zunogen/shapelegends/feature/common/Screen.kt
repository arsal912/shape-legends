package com.zunogen.shapelegends.feature.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zunogen.shapelegends.LocalApp
import com.zunogen.shapelegends.data.Settings
import com.zunogen.shapelegends.game.save.SaveState
import com.zunogen.shapelegends.ui.theme.LocalFrameSize

/**
 * The 360 dp tall design stage, vertically centred in the frame. Backgrounds go outside it so they
 * fill the whole window; content inside uses the design's coordinates.
 */
@Composable
fun DesignStage(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val frame = LocalFrameSize.current
    Box(Modifier.fillMaxSize().padding(com.zunogen.shapelegends.ui.theme.LocalSafePadding.current), contentAlignment = Alignment.Center) {
        Box(modifier.fillMaxWidth().height(maxOf(360.dp, minOf(frame.height, 420.dp))), content = content)
    }
}

/** Places a child at design coordinates measured from the left edge. */
fun Modifier.at(x: Dp, y: Dp): Modifier = this.offset(x, y)

/** Places a child so its right edge sits [right] dp from the frame's right edge (design: 800 − x − w). */
@android.annotation.SuppressLint("ModifierFactoryExtensionFunction") // Needs BoxScope for align().
fun BoxScope.atRight(right: Dp, y: Dp): Modifier = Modifier.align(Alignment.TopEnd).offset(-right, y)

/** Horizontally centred child at design y. */
@android.annotation.SuppressLint("ModifierFactoryExtensionFunction") // Needs BoxScope for align().
fun BoxScope.atCenter(y: Dp): Modifier = Modifier.align(Alignment.TopCenter).offset(y = y)

@Composable
fun saveState(): SaveState? {
    val s by LocalApp.current.store.state.collectAsState()
    return s
}

@Composable
fun settingsState(): State<Settings> = LocalApp.current.store.settings.collectAsState()

/** Reward reveals play instantly with Reduce motion or "Skip reward animations". */
@Composable
fun skipRewardAnims(): Boolean = com.zunogen.shapelegends.ui.theme.LocalReduceMotion.current || settingsState().value.skipRewardAnimations
