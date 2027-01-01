package com.zunogen.shapelegends.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zunogen.shapelegends.ui.fighter.PathCache

/** One path of an icon: SVG path data plus fill and/or stroke, in a [IconSpec.viewBox] square. */
data class IconPart(val d: String, val fill: Color? = null, val stroke: Color? = null, val strokeWidth: Float = 2f, val evenOdd: Boolean = false, val alpha: Float = 1f)

data class IconSpec(val parts: List<IconPart>, val viewBox: Float = 24f)

fun strokeIcon(d: String, color: Color, width: Float = 2f) = IconSpec(listOf(IconPart(d, stroke = color, strokeWidth = width)))
fun fillIcon(d: String, color: Color) = IconSpec(listOf(IconPart(d, fill = color)))

/** Draws design icons straight from their SVG path data, so every icon matches the canvas. */
@Composable
fun ZIcon(spec: IconSpec, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val k = this.size.width / spec.viewBox
        scale(k, k, Offset.Zero) {
            for (p in spec.parts) {
                val path = PathCache.get(p.d, p.evenOdd)
                p.fill?.let { drawPath(path, it, alpha = p.alpha) }
                p.stroke?.let { drawPath(path, it, alpha = p.alpha, style = Stroke(p.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
            }
        }
    }
}

@Composable
fun ZIcon(d: String, size: Dp, stroke: Color? = null, fill: Color? = null, strokeWidth: Float = 2f, modifier: Modifier = Modifier) =
    ZIcon(IconSpec(listOf(IconPart(d, fill, stroke, strokeWidth))), size, modifier)

/** The dice icon from S05: rounded frame plus five pips. */
val DiceIcon = IconSpec(
    listOf(IconPart(IconPaths.DICE_FRAME, stroke = Color(0xFFF4F6FF), strokeWidth = 2f)) +
        listOf(8f to 8f, 16f to 8f, 12f to 12f, 8f to 16f, 16f to 16f).map { (x, y) ->
            IconPart("M${x - 1.6f} $y A1.6 1.6 0 1 0 ${x + 1.6f} $y A1.6 1.6 0 1 0 ${x - 1.6f} $y Z", fill = Color(0xFFF4F6FF))
        },
)

/** Path data for icons used across screens (from the design boards). */
object IconPaths {
    const val BACK = "M15 5 L8 12 L15 19"
    const val NEXT = "M9 5 L16 12 L9 19"
    const val CLOSE = "M6 6 L18 18 M18 6 L6 18"
    const val CHECK = "M5 12 L10 17 L19 7"
    const val ALERT = "M12 7 V13 M12 17 V17.5"
    const val PLAY = "M8 5 L19 12 L8 19 Z"
    const val PAUSE = "M6 4 H10 V20 H6 Z M14 4 H18 V20 H14 Z"
    const val SETTINGS = "M10.3 2 H13.7 L14.3 4.6 A7.5 7.5 0 0 1 16.2 5.7 L18.7 4.8 L20.4 7.7 L18.4 9.5 A7.5 7.5 0 0 1 18.4 11.7 L20.4 13.5 L18.7 16.4 L16.2 15.5 A7.5 7.5 0 0 1 14.3 16.6 L13.7 19.2 H10.3 L9.7 16.6 A7.5 7.5 0 0 1 7.8 15.5 L5.3 16.4 L3.6 13.5 L5.6 11.7 A7.5 7.5 0 0 1 5.6 9.5 L3.6 7.7 L5.3 4.8 L7.8 5.7 A7.5 7.5 0 0 1 9.7 4.6 Z M9 10.6 A3 3 0 1 0 15 10.6 A3 3 0 1 0 9 10.6 Z"
    const val QUESTS = "M6 3 H18 A2 2 0 0 1 20 5 V19 A2 2 0 0 1 18 21 H6 A2 2 0 0 1 4 19 V5 A2 2 0 0 1 6 3 Z M8 8 H16 M8 12 H16 M8 16 H13"
    const val CALENDAR = "M5 5 H19 A2 2 0 0 1 21 7 V19 A2 2 0 0 1 19 21 H5 A2 2 0 0 1 3 19 V7 A2 2 0 0 1 5 5 Z M3 10 H21 M8 3 V7 M16 3 V7"
    const val MAIL = "M5 5 H19 A2 2 0 0 1 21 7 V17 A2 2 0 0 1 19 19 H5 A2 2 0 0 1 3 17 V7 A2 2 0 0 1 5 5 Z M3 7 L12 13 L21 7"
    const val BAG = "M5 8 H19 L18 20 H6 Z M9 8 V6 A3 3 0 0 1 15 6 V8"
    const val GRID = "M4 4 H11 V11 H4 Z M13 4 H20 V11 H13 Z M4 13 H11 V20 H4 Z M13 13 H20 V20 H13 Z"
    const val TEAM = "M5.5 8 A3.5 3.5 0 1 0 12.5 8 A3.5 3.5 0 1 0 5.5 8 Z M3 20 A6 6 0 0 1 15 20 M14.5 9 A2.5 2.5 0 1 0 19.5 9 A2.5 2.5 0 1 0 14.5 9 Z M16 14 A5 5 0 0 1 21 19"
    const val FLASK = "M9 3 H15 M10 3 V9 L5 19 A1.5 1.5 0 0 0 6.3 21 H17.7 A1.5 1.5 0 0 0 19 19 L14 9 V3 M7.5 15 H16.5"
    const val FLAG = "M5 21 V4 M5 4 H16 L14 8 L16 12 H5"
    const val TOWER = "M7 21 V9 H17 V21 Z M6 9 V5 H9 V7 H11 V5 H13 V7 H15 V5 H18 V9 M11 21 V17 H13 V21"
    const val LOCK = "M7 11 H17 A1 1 0 0 1 18 12 V20 A1 1 0 0 1 17 21 H7 A1 1 0 0 1 6 20 V12 A1 1 0 0 1 7 11 Z M9 11 V8 A3 3 0 0 1 15 8 V11"
    const val BOLT = "M13 2 L5 14 H11 L10 22 L18 10 H12 Z"
    const val STAR = "M12 2 L14.9 8.6 L22 9.3 L16.6 14 L18.2 21 L12 17.3 L5.8 21 L7.4 14 L2 9.3 L9.1 8.6 Z"
    const val STAR_BIG = "M12 1 L14.6 8.4 L22 9.2 L16.4 14 L18.2 21.6 L12 17.6 L5.8 21.6 L7.6 14 L2 9.2 L9.4 8.4 Z"
    const val SWORD = "M14.5 3 L21 3 L21 9.5 L11 19.5 L8.5 17 L6.5 19 L5 17.5 L7 15.5 L4.5 13 Z"
    const val SWORD_FULL = "M14.5 3 L21 3 L21 9.5 L11 19.5 L8.5 17 L6.5 19 L7.5 20.5 L5.5 22 L2 18.5 L3.5 16.5 L5 17.5 L7 15.5 L4.5 13 Z"
    const val SHIELD = "M12 2 L20 5 V11 C20 16 16.5 19.5 12 22 C7.5 19.5 4 16 4 11 V5 Z"
    const val FLAME = "M12 2 C13 6 18 8.5 18 14 A6 6 0 0 1 6 14 C6 10.5 8.5 9 9 6 C10 8 11 8.6 12 9 C12.3 6.5 11.2 4.4 12 2 Z"
    const val PERSON = "M8 8 A4 4 0 1 0 16 8 A4 4 0 1 0 8 8 M4 21 A8 8 0 0 1 20 21"
    const val PENCIL = "M4 20 H8 L19 9 L15 5 L4 16 Z"
    const val CHEST = "M2 10 H22 V21 H2 Z M4 4 H20 L22 10 H2 Z"
    const val CHEST_LOCK = "M10 10 H14 V15 H10 Z"
    const val DICE_FRAME = "M7 3 H17 A4 4 0 0 1 21 7 V17 A4 4 0 0 1 17 21 H7 A4 4 0 0 1 3 17 V7 A4 4 0 0 1 7 3 Z"
    const val HEX = "M12 2 L21 7 L21 17 L12 22 L3 17 L3 7 Z"
    const val TROPHY = "M7 4 H17 V9 A5 5 0 0 1 7 9 Z M7 6 H4 A3 3 0 0 0 7 11 M17 6 H20 A3 3 0 0 1 17 11 M12 14 V18 M8 21 H16 M10 18 H14"
    const val INFO = "M12 11 V17 M12 7 V7.5 M2 12 A10 10 0 1 0 22 12 A10 10 0 1 0 2 12 Z"
    const val SWAP = "M4 8 H18 L14 4 M20 16 H6 L10 20"
    const val RECYCLE = "M7 19 H4 L7 14 M17 19 H20 L17 14 M12 4 L9 9 M12 4 L15 9 M8 11 L5 16 M16 11 L19 16 M9 19 H15"
    const val PLUS = "M12 5 V19 M5 12 H19"
    const val MINUS = "M5 12 H19"
    const val TRASH = "M4 7 H20 M9 7 V4 H15 V7 M6 7 L7 20 H17 L18 7"
    const val SORT = "M7 4 V20 M3 8 L7 4 L11 8 M17 20 V4 M13 16 L17 20 L21 16"
    const val SEARCH = "M4 11 A7 7 0 1 0 18 11 A7 7 0 1 0 4 11 Z M16 16 L21 21"
    const val EYE = "M2 12 C5 6 19 6 22 12 C19 18 5 18 2 12 Z M9 12 A3 3 0 1 0 15 12 A3 3 0 1 0 9 12 Z"
    const val GIFT = "M3 9 H21 V13 H3 Z M5 13 H19 V21 H5 Z M12 9 V21 M12 9 C10 5 6 5 7 8 C8 10 12 9 12 9 Z M12 9 C14 5 18 5 17 8 C16 10 12 9 12 9 Z"
    const val CROWN = "M3 18 L5 7 L10 12 L12 5 L14 12 L19 7 L21 18 Z"
    const val SPARK = "M12 2 L14 9 L21 7 L16 12 L21 17 L14 15 L12 22 L10 15 L3 17 L8 12 L3 7 L10 9 Z"
    const val DASH = "M3 13 L13 13 L10 20 L21 9 L11 9 L14 3 Z"
    const val MUSIC = "M9 18 V5 L20 3 V16 M6 18 A3 3 0 1 0 12 18 A3 3 0 1 0 6 18 Z M17 16 A3 3 0 1 0 23 16 A3 3 0 1 0 17 16 Z"
    const val SPEAKER = "M4 9 H8 L13 5 V19 L8 15 H4 Z M16 9 A4 4 0 0 1 16 15 M18.5 6.5 A7.5 7.5 0 0 1 18.5 17.5"
    const val PHONE = "M7 2 H17 A2 2 0 0 1 19 4 V20 A2 2 0 0 1 17 22 H7 A2 2 0 0 1 5 20 V4 A2 2 0 0 1 7 2 Z M11 18 H13"
    const val GAMEPAD = "M6 8 H18 A4 4 0 0 1 22 12 V14 A4 4 0 0 1 14.5 16 L13 14 H11 L9.5 16 A4 4 0 0 1 2 14 V12 A4 4 0 0 1 6 8 Z M7 11 V13 M6 12 H8 M16 11.5 V11.6 M18 13 V13.1"
    const val HELP = "M2 12 A10 10 0 1 0 22 12 A10 10 0 1 0 2 12 Z M9.5 9.5 A2.5 2.5 0 1 1 12 12 V14 M12 17 V17.5"
    const val DATABASE = "M4 6 C4 3 20 3 20 6 V18 C20 21 4 21 4 18 Z M4 6 C4 9 20 9 20 6 M4 12 C4 15 20 15 20 12"
    const val ABOUT = "M2 12 A10 10 0 1 0 22 12 A10 10 0 1 0 2 12 Z M12 11 V17 M12 7 V7.5"
    const val STAR_OUTLINE = STAR
    const val CHART = "M4 20 V10 M10 20 V4 M16 20 V13 M22 20 H2"
}
