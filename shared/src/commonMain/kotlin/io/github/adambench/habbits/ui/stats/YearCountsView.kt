package io.github.adambench.habbits.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.adambench.habbits.domain.HabitStatus
import io.github.adambench.habbits.domain.stats.HabitYear
import io.github.adambench.habbits.domain.stats.YearCounts

private val MONTH_INITIALS = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")

/** How many times each habit was done in one calendar year. */
@Composable
fun YearCountsView(counts: YearCounts, onSelectYear: (Int) -> Unit) {
    var leastFirst by remember { mutableStateOf(false) }
    var openId by remember(counts.year) { mutableStateOf<String?>(null) }
    // Morning and evening pairs share names, so those also show their window.
    val duplicated = counts.habits.groupBy { it.habit.label }.filterValues { it.size > 1 }.keys
    val nameOf: (HabitYear) -> String = { item ->
        if (item.habit.label in duplicated) {
            "${item.habit.label} · ${item.habit.category.displayName}"
        } else {
            item.habit.label
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = { onSelectYear(counts.year - 1) },
                enabled = counts.year > counts.firstYear,
            ) { Text("‹ ${counts.year - 1}") }
            Text(
                text = "${counts.year}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            TextButton(
                onClick = { onSelectYear(counts.year + 1) },
                enabled = counts.year < counts.lastYear,
            ) { Text("${counts.year + 1} ›") }
        }

        if (counts.times == 0) {
            Text(
                text = "You have not logged any habits in ${counts.year}.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile("${counts.times}", "Times done", Modifier.weight(1f))
            Tile("${counts.activeDays}", "Active days", Modifier.weight(1f))
        }

        if (counts.wentWell.isNotEmpty()) {
            Section("You did these well") {
                counts.wentWell.forEach { HighlightRow(nameOf(it), it) }
            }
        }
        if (counts.needsWork.isNotEmpty()) {
            Section("You missed these the most") {
                counts.needsWork.forEach { HighlightRow(nameOf(it), it) }
            }
        }

        Section("Times done each month") {
            CountBars(MONTH_INITIALS.zip(counts.months))
        }

        Section("Times done for each habit") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Most done first", filled = !leastFirst, onClick = { leastFirst = false })
                Pill("Least done first", filled = leastFirst, onClick = { leastFirst = true })
            }
            Spacer(Modifier.height(8.dp))
            val most = counts.habits.maxOf { it.times }.coerceAtLeast(1)
            val ordered = if (leastFirst) counts.habits.sortedBy { it.times } else counts.habits
            ordered.forEach { item ->
                CountRow(
                    name = nameOf(item),
                    item = item,
                    most = most,
                    open = openId == item.habit.id,
                    onClick = { openId = if (openId == item.habit.id) null else item.habit.id },
                )
            }
        }

        Text(
            text = "Tap a habit to see each month. The count includes every time you logged a " +
                "habit. The percentage only uses the days when the habit was due.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HighlightRow(name: String, item: HabitYear) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "${item.doneWhenDue} of ${item.due} days",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = item.percent.orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
            modifier = Modifier.width(48.dp),
        )
    }
}

@Composable
private fun CountRow(name: String, item: HabitYear, most: Int, open: Boolean, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (item.times == 1) "1 time" else "${item.times} times",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(item.times.toFloat() / most)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
        val detail = listOfNotNull(
            item.habit.status.takeIf { it != HabitStatus.Active }?.displayLabel,
            item.percent?.let { "${item.doneWhenDue} of ${item.due} due days ($it)" },
            item.total?.let { "$it ${item.habit.unit.orEmpty()} in total" },
        ).joinToString(" · ")
        if (detail.isNotEmpty()) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (open) {
            Spacer(Modifier.height(12.dp))
            CountBars(MONTH_INITIALS.zip(item.months))
        }
    }
}

/** Rounded down, as everywhere else on the stats screen. */
private val HabitYear.percent: String?
    get() = rate?.let { "${(it * 100).toInt()}%" }
