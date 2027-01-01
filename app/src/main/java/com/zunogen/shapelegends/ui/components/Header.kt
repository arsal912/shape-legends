package com.zunogen.shapelegends.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zunogen.shapelegends.ui.theme.RussoOne
import com.zunogen.shapelegends.ui.theme.Rubik
import com.zunogen.shapelegends.ui.theme.ZunoColors

/**
 * The design's screen header: back button, optional overline, title, then trailing content
 * pushed to the right. Sits at x = 24, y = [top], 44 dp tall.
 */
@Composable
fun ScreenHeader(
    title: String,
    onBack: () -> Unit,
    backLabel: String,
    modifier: Modifier = Modifier,
    overline: String? = null,
    overlineColor: Color = ZunoColors.textSecondary,
    subtitle: String? = null,
    top: Dp = 12.dp,
    titleSize: TextUnit = 22.sp,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.padding(start = 24.dp, end = 24.dp, top = top).fillMaxWidth().heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BackButton(onBack, backLabel)
        Column {
            if (overline != null) Text(overline, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 2.sp, color = overlineColor, maxLines = 1)
            Text(title, style = TextStyle(fontFamily = RussoOne, fontSize = titleSize, lineHeight = (titleSize.value + 6).sp, color = ZunoColors.textPrimary), maxLines = 1)
        }
        if (subtitle != null) Text(subtitle, fontFamily = Rubik, fontSize = 12.sp, color = ZunoColors.textSecondary, maxLines = 1)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically, content = trailing)
    }
}

/** Gold star counter chip ("72 / 90"). */
@Composable
fun StarTotal(text: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier.height(32.dp).clip(shape).background(Color(0xD9121933)).border(1.dp, Color(0x73FFC83D), shape).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ZIcon(IconPaths.STAR, 16.dp, fill = ZunoColors.feedbackReward)
        Text(text, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ZunoColors.feedbackRewardSoft)
    }
}

/** A reward tile used on stage detail and results screens. */
@Composable
fun RewardTile(c: Currency, amount: String, modifier: Modifier = Modifier, label: String? = null, highlight: Boolean = false, iconSize: Dp = 22.dp, height: Dp = 50.dp, badge: String? = null) {
    val shape = RoundedCornerShape(12.dp)
    androidx.compose.foundation.layout.Box(modifier.height(height)) {
        if (label == null) {
            Column(
                Modifier.fillMaxWidth().height(height).clip(shape).background(ZunoColors.surfaceSunken).border(1.dp, if (highlight) ZunoColors.feedbackReward else Color.White.copy(alpha = 0.08f), shape),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            ) {
                CurrencyIcon(c, iconSize)
                Text(amount, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZunoColors.textPrimary)
            }
        } else {
            Row(
                Modifier.fillMaxWidth().height(height).clip(shape).background(ZunoColors.surfaceRaised).border(1.dp, if (highlight) ZunoColors.feedbackReward else Color.White.copy(alpha = 0.08f), shape),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
            ) {
                CurrencyIcon(c, iconSize)
                Column {
                    Text(amount, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ZunoColors.textPrimary)
                    Text(label, fontFamily = Rubik, fontSize = 11.sp, color = ZunoColors.textSecondary)
                }
            }
        }
        if (badge != null) {
            androidx.compose.foundation.layout.Box(
                Modifier.align(Alignment.TopCenter).offset(y = (-7).dp).clip(RoundedCornerShape(6.dp)).background(ZunoColors.feedbackReward).padding(horizontal = 5.dp, vertical = 1.dp),
            ) { Text(badge, fontFamily = Rubik, fontWeight = FontWeight.Bold, fontSize = 10.sp, lineHeight = 12.sp, color = ZunoColors.feedbackRewardInk) }
        }
    }
}
