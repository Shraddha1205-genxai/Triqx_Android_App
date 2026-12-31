package com.example.triqx.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import com.example.triqx.data.local.ChatMessage
import com.example.triqx.ui.theme.Dimens
import com.example.triqx.ui.theme.TriqxIcons

/** Every place [query] appears in [text], ignoring case. */
internal fun matchRanges(text: String, query: String): List<IntRange> {
    val wanted = query.trim()
    if (wanted.isEmpty()) return emptyList()
    val ranges = mutableListOf<IntRange>()
    var start = text.indexOf(wanted, ignoreCase = true)
    while (start >= 0) {
        val end = start + wanted.length
        ranges += start until end
        start = text.indexOf(wanted, startIndex = end, ignoreCase = true)
    }
    return ranges
}

/** Email subject as shown in the bubble; null for chats. */
internal val ChatMessage.subject: String?
    get() = subText?.removePrefix("Subject:")?.trim()?.takeIf { it.isNotEmpty() }

internal fun ChatMessage.matches(query: String): Boolean =
    matchRanges(bodyText, query).isNotEmpty() || matchRanges(subject.orEmpty(), query).isNotEmpty()

/** Marks the matches: a soft tint, or the bubble's colours swapped in the message being looked at. */
internal fun highlightMatches(
    text: String,
    query: String,
    isCurrent: Boolean,
    textColor: Color,
    bubbleColor: Color
): AnnotatedString = buildAnnotatedString {
    append(text)
    val style = if (isCurrent) SpanStyle(color = bubbleColor, background = textColor)
    else SpanStyle(background = textColor.copy(alpha = 0.25f))
    matchRanges(text, query).forEach { addStyle(style, it.first, it.last + 1) }
}

/**
 * Replaces the chat's top bar while searching. [position] counts from the newest match, which is 1;
 * the up button goes to older messages.
 */
@Composable
internal fun ChatSearchTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    position: Int,
    matchCount: Int,
    onOlder: () -> Unit,
    onNewer: () -> Unit,
    onClose: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    ChatHeaderRow {
        ChatHeaderPart {
            ChatHeaderIcon(TriqxIcons.Close, "Close search", onClose, width = ChatHeaderPartHeight)
        }
        ChatHeaderPart(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .heightIn(min = ChatHeaderPartHeight)
                    .padding(horizontal = Dimens.SpacingStandard),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search in this chat",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                }
                if (query.isNotBlank()) {
                    Text(
                        text = if (matchCount == 0) "No results" else "$position of $matchCount",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
        ChatHeaderPart {
            Row {
                ChatHeaderIcon(TriqxIcons.KeyboardArrowUp, "Older match", onOlder, enabled = position < matchCount)
                ChatHeaderIcon(TriqxIcons.KeyboardArrowDown, "Newer match", onNewer, enabled = position > 1)
            }
        }
    }
}
