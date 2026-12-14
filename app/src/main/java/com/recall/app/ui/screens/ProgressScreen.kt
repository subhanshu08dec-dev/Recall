package com.recall.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.recall.app.domain.Recall
import com.recall.app.domain.RevisionEngine
import com.recall.app.ui.Fmt
import com.recall.app.ui.RecallViewModel
import com.recall.app.ui.components.EmptyState
import com.recall.app.ui.components.SectionHeader
import com.recall.app.ui.components.StatBlock
import com.recall.app.ui.theme.LocalStatusColors
import com.recall.app.ui.theme.Space
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

@Composable
fun ProgressScreen(vm: RecallViewModel, contentPadding: PaddingValues) {
    val allOrNull by vm.allTopics.collectAsStateWithLifecycle()
    val revisions by vm.revisions.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val all = allOrNull ?: return
    val active = all.filter { !it.archived }

    val days = revisions.map { it.doneOn }.toHashSet()
    var streak = 0
    var cursor = if (today in days) today else today - 1
    while (cursor in days) {
        streak++
        cursor--
    }
    val thisWeekStart = LocalDate.ofEpochDay(today).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
    val weeks = (11 downTo 0).map { w ->
        val start = thisWeekStart - w * 7
        revisions.count { it.doneOn in start until start + 7 }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + Space.xl),
    ) {
        item {
            Column(
                Modifier
                    .statusBarsPadding()
                    .padding(start = Space.gutter, end = Space.gutter, top = Space.xl),
            ) {
                Text("Progress", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(Space.xs))
                Text(
                    "Your learning journey so far.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (all.isEmpty()) {
            item { EmptyState("No journey yet", "Progress appears here once you add topics and start revising.") }
            return@LazyColumn
        }

        item { SectionHeader("At a glance") }
        item {
            Column(Modifier.padding(horizontal = Space.gutter, vertical = Space.s), verticalArrangement = Arrangement.spacedBy(Space.l)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.l)) {
                    StatBlock(active.size.toString(), "Active topics", Modifier.weight(1f))
                    StatBlock(revisions.size.toString(), "Revisions done", Modifier.weight(1f))
                    StatBlock(Fmt.plural(streak, "day"), "Current streak", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.l)) {
                    StatBlock(active.count { it.nextDue <= today }.toString(), "Pending now", Modifier.weight(1f))
                    StatBlock(active.count { it.stage >= RevisionEngine.LADDER_SIZE }.toString(), "In lifetime mode", Modifier.weight(1f))
                }
            }
        }

        item { SectionHeader("Revisions per week") }
        item {
            WeekBars(
                weeks,
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.outlineVariant,
                Modifier
                    .padding(horizontal = Space.gutter, vertical = Space.s)
                    .fillMaxWidth()
                    .height(120.dp)
                    .semantics { contentDescription = "Revisions per week for the last 12 weeks: ${weeks.joinToString()}" },
            )
            Row(Modifier.padding(horizontal = Space.gutter)) {
                Text("12 weeks ago", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text("This week · ${weeks.last()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

    }
}

@Composable
private fun WeekBars(values: List<Int>, bar: Color, base: Color, modifier: Modifier) {
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    Canvas(modifier) {
        val n = values.size
        val gap = 6.dp.toPx()
        val w = (size.width - gap * (n - 1)) / n
        values.forEachIndexed { i, v ->
            val x = i * (w + gap)
            val h = if (v == 0) 2.dp.toPx() else (size.height - 2.dp.toPx()) * v / max + 2.dp.toPx()
            drawRoundRect(
                color = if (v == 0) base else if (i == n - 1) bar else bar.copy(alpha = 0.55f),
                topLeft = Offset(x, size.height - h),
                size = Size(w, h),
                cornerRadius = CornerRadius(2.dp.toPx()),
            )
        }
    }
}
