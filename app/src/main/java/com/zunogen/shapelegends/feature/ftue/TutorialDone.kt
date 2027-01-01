package com.zunogen.shapelegends.feature.ftue

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.LocalApp
import com.zunogen.shapelegends.feature.common.DesignStage
import com.zunogen.shapelegends.feature.common.saveState
import com.zunogen.shapelegends.game.save.GameLogic
import com.zunogen.shapelegends.game.save.Starters
import com.zunogen.shapelegends.game.util.Num
import com.zunogen.shapelegends.ui.components.ButtonKind
import com.zunogen.shapelegends.ui.components.Currency
import com.zunogen.shapelegends.ui.components.CurrencyIcon
import com.zunogen.shapelegends.ui.components.Glow
import com.zunogen.shapelegends.ui.components.IconPaths
import com.zunogen.shapelegends.ui.components.LocalFeedback
import com.zunogen.shapelegends.ui.components.ZButton
import com.zunogen.shapelegends.ui.components.ZIcon
import com.zunogen.shapelegends.ui.components.screenBackground
import com.zunogen.shapelegends.ui.fighter.ShapeFighter
import com.zunogen.shapelegends.ui.theme.RussoOne
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoColors
import kotlinx.coroutines.launch

/** S07 · You're ready! Starter rewards, claimed exactly once. */
@Composable
fun TutorialDoneScreen(onHome: () -> Unit) {
    val app = LocalApp.current
    val s = saveState() ?: return
    val scope = rememberCoroutineScope()
    val fx = LocalFeedback.current
    val claimed = "ftue:rewards" in s.claims
    val chosen = s.shapes.firstOrNull()?.genome?.seed
    val others = remember(chosen) { Starters.ALL.filter { it.seed != chosen }.map { it.genome } }
    val bump by animateFloatAsState(if (claimed) 1.04f else 1f, tween(200), label = "bump")
    Box(Modifier.fillMaxSize().screenBackground(ZunoColors.surfaceBase, Glow(400f, 120f, 380f, 220f, Color(0xFF2A2166)))) {
        DesignStage {
            Column(Modifier.fillMaxWidth().padding(top = 22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("YOU'RE READY!", style = TextStyle(fontFamily = RussoOne, fontSize = 34.sp, lineHeight = 40.sp, color = ZunoColors.feedbackReward, shadow = Shadow(Color(0xFF7A4E00), Offset(0f, 6f), 0f)))
                Text("Tutorial complete. Here is everything you need to start.", fontFamily = Rubik, fontSize = 14.sp, color = ZunoColors.textSoft)
            }
            Row(Modifier.align(Alignment.TopCenter).padding(top = 104.dp).width(672.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                val r = GameLogic.TUTORIAL_REWARD
                RewardTile(claimed, bump, Currency.Coins, Num.full(r.coins), "Coins")
                RewardTile(claimed, bump, Currency.Gems, Num.full(r.gems), "Gems")
                RewardTile(claimed, bump, Currency.Cores, Num.full(r.cores), "Forge Cores")
                Tile(claimed, bump, gap = 0) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        others.forEachIndexed { i, g -> ShapeFighter(g, 62.dp, flip = i == 1, showShadow = false) }
                    }
                    Text("+${others.size} Shapes", fontFamily = RussoOne, fontSize = 18.sp, color = ZunoColors.textPrimary)
                    Text("joined your team", fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
                }
            }
            Box(Modifier.align(Alignment.TopCenter).padding(top = 276.dp)) {
                if (!claimed) ZButton("CLAIM REWARDS", {
                    fx.claim()
                    scope.launch { app.store.claim("ftue:rewards") { GameLogic.tutorialRewards(it, app.time.now(), app.balance) } }
                }, Modifier.width(280.dp), kind = ButtonKind.Reward, height = 52.dp, radius = 16.dp, fontSize = 18.sp, display = true)
                else ZButton("GO TO HOME", onHome, Modifier.width(280.dp), height = 52.dp, radius = 16.dp, fontSize = 18.sp, display = true)
            }
        }
    }
}

@Composable
private fun RowScope.RewardTile(claimed: Boolean, bump: Float, c: Currency, amount: String, label: String) = Tile(claimed, bump) {
    CurrencyIcon(c, 44.dp)
    Text(amount, fontFamily = RussoOne, fontSize = 22.sp, color = ZunoColors.textPrimary)
    Text(label, fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary)
}

@Composable
private fun RowScope.Tile(claimed: Boolean, bump: Float, gap: Int = 6, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(Modifier.weight(1f).height(144.dp).graphicsLayer { scaleX = bump; scaleY = bump }) {
        Column(
            Modifier.fillMaxSize()
                .let { if (claimed) it.shadow(18.dp, shape, ambientColor = ZunoColors.feedbackReward, spotColor = ZunoColors.feedbackReward) else it }
                .clip(shape).background(ZunoColors.surfaceRaised).border(2.dp, if (claimed) ZunoColors.feedbackReward else ZunoColors.lineDefault, shape).padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(gap.dp, Alignment.CenterVertically),
        ) { content() }
        if (claimed) Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(22.dp).clip(RoundedCornerShape(999.dp)).background(ZunoColors.feedbackSuccess), contentAlignment = Alignment.Center) {
            ZIcon(IconPaths.CHECK, 13.dp, stroke = Color(0xFF052E16), strokeWidth = 3f)
        }
    }
}
