package com.example.triqx.ui.priority

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.triqx.data.local.ObligationEntity
import com.example.triqx.data.local.isOpen
import com.example.triqx.ui.components.NoResults
import com.example.triqx.ui.components.dockedSearchBarClearance
import com.example.triqx.ui.theme.Dimens
import java.math.BigDecimal

/** Tasks whose title, person or amount matches; open ones first by due date, then the latest finished. */
internal fun searchTasks(tasks: List<ObligationEntity>, query: String): List<ObligationEntity> {
    val text = query.trim()
    val number = text.filterNot { it == ',' || it == '₹' || it.isWhitespace() }
    val matches = tasks.filter {
        it.status != "Deleted" &&
            (it.title.contains(text, ignoreCase = true) ||
                it.identity.contains(text, ignoreCase = true) ||
                amountMatches(it.amount, number))
    }
    val (open, finished) = matches.partition { it.isOpen }
    return open.sortedBy { it.dueTimestamp ?: Long.MAX_VALUE } +
        finished.sortedByDescending { it.completedAt ?: it.createdAt }
}

/** "1500" finds 1,500 and, while still typing, 15,000; it does not find 21,500. */
private fun amountMatches(amount: Double?, number: String): Boolean =
    amount != null && number.toDoubleOrNull() != null &&
        (number.toDouble() == amount || BigDecimal.valueOf(amount).toPlainString().startsWith(number))

/** Search results from both tabs, under an "Open" and a "Done" heading. */
@Composable
internal fun TaskSearchResults(
    tasks: List<ObligationEntity>,
    query: String,
    now: Long,
    onComplete: (ObligationEntity) -> Unit,
    onOpenDetails: (ObligationEntity) -> Unit,
    onRestore: (ObligationEntity) -> Unit
) {
    val results = remember(tasks, query) { searchTasks(tasks, query) }
    if (results.isEmpty()) {
        NoResults(query)
        return
    }
    val (open, finished) = results.partition { it.isOpen }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Dimens.SpacingStandard,
            end = Dimens.SpacingStandard,
            bottom = dockedSearchBarClearance()
        )
    ) {
        listOf("Open" to open, "Done" to finished).forEach { (label, items) ->
            if (items.isEmpty()) return@forEach
            item(key = label) {
                Text(
                    text = "$label  ${items.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(
                        start = Dimens.SpacingMicro,
                        top = Dimens.SpacingStandard,
                        bottom = Dimens.SpacingSmall
                    )
                )
            }
            itemsIndexed(items, key = { _, task -> task.id }) { index, task ->
                val shape = groupShape(index, items.size)
                val spacing = Modifier.padding(top = if (index == 0) 0.dp else 2.dp)
                if (task.isOpen) {
                    ObligationRow(task, now, shape, { onComplete(task) }, { onOpenDetails(task) }, spacing)
                } else {
                    CompletedRow(task, now, shape, { onRestore(task) }, spacing)
                }
            }
        }
    }
}
