package com.example.triqx.ui.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.R as LucideR

/** Greys only the chat page uses: patterned wallpaper, panels and incoming bubbles, and the send button with no text. */
class ChatColors(
    val wallpaper: Color,
    val pattern: Color,
    val panel: Color,
    val headerBorder: Color,
    val incoming: Color,
    val sendDisabled: Color,
    val onSendDisabled: Color
)

private val LightChatColors = ChatColors(
    wallpaper = Color(0xFFEBEBEB),
    pattern = Color(0xFFDADADA),
    panel = Color(0xFFFFFFFF),
    headerBorder = Color(0xFFD6D6D6),
    incoming = Color(0xFFFFFFFF),
    sendDisabled = Color(0xFFC9C9C9),
    onSendDisabled = Color(0xFFFFFFFF)
)

private val DarkChatColors = ChatColors(
    wallpaper = Color(0xFF0B0B0B),
    pattern = Color(0xFF2A2A2A),
    panel = Color(0xFF1A1A1A),
    headerBorder = Color(0xFF3A3A3A),
    incoming = Color(0xFF262626),
    sendDisabled = Color(0xFF3A3A3A),
    onSendDisabled = Color(0xFF8A8A8A)
)

/** Follows the app's theme, which can differ from the phone's. */
@Composable
fun chatColors(): ChatColors =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) DarkChatColors else LightChatColors

/** One icon of the pattern: its position inside the repeating tile (in dp) and its tilt. */
private class Doodle(@param:DrawableRes val icon: Int, val x: Int, val y: Int, val angle: Float)

private val TileSize = 160.dp
private val DoodleSize = 22.dp

private val Doodles = listOf(
    Doodle(LucideR.drawable.lucide_ic_message_circle, 14, 12, -8f),
    Doodle(LucideR.drawable.lucide_ic_bell, 92, 6, 10f),
    Doodle(LucideR.drawable.lucide_ic_clock, 54, 52, 0f),
    Doodle(LucideR.drawable.lucide_ic_mail, 122, 58, -10f),
    Doodle(LucideR.drawable.lucide_ic_sparkle, 10, 92, 0f),
    Doodle(LucideR.drawable.lucide_ic_square_check, 84, 102, 8f),
    Doodle(LucideR.drawable.lucide_ic_phone, 128, 120, 0f),
    Doodle(LucideR.drawable.lucide_ic_calendar, 40, 126, -6f)
)

/** Chat background: the same small tile of icons repeated across the page. */
@Composable
fun ChatWallpaper(modifier: Modifier = Modifier) {
    val colors = chatColors()
    val painters = Doodles.map { painterResource(it.icon) }

    Canvas(modifier = modifier.clipToBounds().background(colors.wallpaper)) {
        val tile = TileSize.toPx()
        val iconSize = DoodleSize.toPx()
        val tint = ColorFilter.tint(colors.pattern)

        for (row in 0..(size.height / tile).toInt()) {
            for (column in 0..(size.width / tile).toInt()) {
                Doodles.forEachIndexed { index, doodle ->
                    translate(column * tile + doodle.x.dp.toPx(), row * tile + doodle.y.dp.toPx()) {
                        rotate(doodle.angle, pivot = Offset(iconSize / 2, iconSize / 2)) {
                            with(painters[index]) { draw(Size(iconSize, iconSize), colorFilter = tint) }
                        }
                    }
                }
            }
        }
    }
}
