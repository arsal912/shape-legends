package com.zunogen.shapelegends.feature.campaign

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.play.core.review.ReviewManagerFactory
import com.google.android.play.core.ktx.launchReview
import com.google.android.play.core.ktx.requestReview
import com.zunogen.shapelegends.game.model.Pose
import com.zunogen.shapelegends.game.procgen.Genome
import com.zunogen.shapelegends.ui.components.ButtonKind
import com.zunogen.shapelegends.ui.components.ZButton
import com.zunogen.shapelegends.ui.fighter.ShapeFighter
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoColors
import kotlinx.coroutines.launch

/**
 * S96 · Rate the game, over the Victory screen after a 3-star boss win (at most every 60 days).
 * "Yes" hands over to Android's own review sheet; the game never sees the rating. "Not really"
 * offers feedback by email instead.
 */
@Composable
fun RatePrompt(hero: Genome?, skin: Int, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf("ask") }
    BackHandler { onDone() }
    Box(Modifier.fillMaxSize().background(Color(0xC7050814)).clickable(remember { MutableInteractionSource() }, null) {}, contentAlignment = Alignment.Center) {
        val shape = RoundedCornerShape(22.dp)
        Column(
            Modifier.width(400.dp).clip(shape).background(ZunoColors.surfaceRaised)
                .border(1.dp, if (step == "ask") Color(0x73FFC83D) else Color.White.copy(alpha = 0.14f), shape).padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = if (step == "ask") Alignment.CenterHorizontally else Alignment.Start, verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (step == "ask") {
                hero?.let { ShapeFighter(it, 110.dp, pose = Pose.Victory, animate = true, skin = skin) }
                Text("Enjoying Shape Legends?", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = ZunoColors.textPrimary)
                Text("That boss never stood a chance. Would you tell us how we are doing?", fontFamily = Rubik, fontSize = 13.sp, lineHeight = 19.sp, color = ZunoColors.textSoft, textAlign = TextAlign.Center)
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ZButton("Not really", { step = "feedback" }, Modifier.weight(1f), kind = ButtonKind.Secondary, fontSize = 14.sp)
                    ZButton("Yes, love it!", {
                        val activity = context as? Activity
                        scope.launch {
                            // The sheet may not appear (quota, or not installed from Play); then open the listing.
                            val shown = activity != null && runCatching {
                                val manager = ReviewManagerFactory.create(activity)
                                manager.launchReview(activity, manager.requestReview())
                            }.isSuccess
                            if (!shown) runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.zunogen.shapelegends")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                            onDone()
                        }
                    }, Modifier.weight(1f), kind = ButtonKind.Reward, fontSize = 14.sp, glow = false)
                }
            } else {
                Text("Sorry to hear that", fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = ZunoColors.textPrimary)
                Text("Tell us what would make Shape Legends better. We read every message.", fontFamily = Rubik, fontSize = 13.sp, lineHeight = 19.sp, color = ZunoColors.textSoft)
                ZButton("Send feedback by email", {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:zunogenofficial@gmail.com?subject=" + Uri.encode("Shape Legends feedback"))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    onDone()
                }, Modifier.fillMaxWidth(), fontSize = 14.sp, glow = false)
                ZButton("Maybe later", onDone, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary, fontSize = 14.sp)
            }
        }
    }
}
