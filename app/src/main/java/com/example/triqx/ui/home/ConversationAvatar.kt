package com.example.triqx.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.triqx.ui.components.AppIcon
import com.example.triqx.ui.theme.Dimens
import com.example.triqx.ui.theme.PixelAvatarColors

/** Who the chat is with (initial on a colour picked from the name), plus a small badge for the source app. */
@Composable
fun ConversationAvatar(
    title: String,
    packageName: String,
    size: Dp,
    shape: Shape = Dimens.SquircleShape,
    onClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val (background, content) = remember(title) { PixelAvatarColors.getColorsForName(title) }
    // Skips emoji and symbols, so a phone number like "+91 98765" shows 9.
    val initial = title.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"

    Box(modifier = Modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(background)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = content
            )
        }
        AppIcon(
            packageName = packageName,
            appName = AppNameResolver.getDisplayName(context, packageName),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 3.dp, y = 3.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.background)
                .padding(2.dp)
                .size(16.dp)
                .clip(CircleShape)
        )
    }
}
