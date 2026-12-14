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
    val status = LocalStatusColors.current
    val active = all.filter { !it.archived }

    val days = revisions.map { it.doneOn }.toHashSet()
    var streak = 0
    var cursor = if (today in days) today else today - 1
    while (cursor in days) {
        streak++
        cursor--
    }
    val last30 = revisions.filter { it.doneOn > today - 30 }
    val forgot = last30.count { it.recall == Recall.FORGOT.code }
    val partial = last30.count { it.recall == Recall.PARTIAL.code }
    val easy = last30.count { it.recall == Recall.EASY.code }
    val retention = if (last30.isEmpty()) null else (easy * 100 + partial * 50) / last30.size

    val thisWeekStart = LocalDate.ofEpochDay(today).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
    val weeks = (11 downTo 0).map { w ->
        val start = thisWeekStart - w * 7
        revisions.count { it.doneOn in start until start + 7 }
    }
    val inMaintenance = active.count { RevisionEngine.isMaintenance(it.stage) }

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
                    StatBlock(inMaintenance.toString(), "In lifetime mode", Modifier.weight(1f))
                    StatBlock(retention?.let { "$it%" } ?: "—", "Recall score, 30 days", Modifier.weight(1f))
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

        item { SectionHeader("Recall, last 30 days", count = last30.size) }
        item {
            Column(Modifier.padding(horizontal = Space.gutter, vertical = Space.s)) {
                if (last30.isEmpty()) {
                    Text("No revisions in the last 30 days.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp)),
                    ) {
                        if (forgot > 0) Box(Modifier.weight(forgot.toFloat()).fillMaxSize().background(status.overdue))
                        if (partial > 0) Box(Modifier.weight(partial.toFloat()).fillMaxSize().background(status.partial))
                        if (easy > 0) Box(Modifier.weight(easy.toFloat()).fillMaxSize().background(status.done))
                    }
                    Spacer(Modifier.height(Space.m))
                    BreakdownRow("Easily", easy, last30.size, status.done)
                    BreakdownRow("Partially", partial, last30.size, status.partial)
                    BreakdownRow("Forgot", forgot, last30.size, status.overdue)
                }
            }
        }

        item { SectionHeader("By exam / course") }
        item {
            Column(Modifier.padding(horizontal = Space.gutter, vertical = Space.s), verticalArrangement = Arrangement.spacedBy(Space.m)) {
                active.groupBy { it.exam.ifBlank { "Uncategorised" } }.toSortedMap(String.CASE_INSENSITIVE_ORDER).forEach { (exam, list) ->
                    val due = list.count { it.nextDue <= today }
                    val progress = list.sumOf { it.stage }.toFloat() / (list.size * RevisionEngine.LADDER_SIZE)
                    Column {
                        Row {
                            Text(exam, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text(
                                "${Fmt.plural(list.size, "topic")}${if (due > 0) " · $due due" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (due > 0) status.overdue else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(2.dp)),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                                    .height(3.dp)
                                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BreakdownRow(label: String, n: Int, total: Int, color: Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Spacer(Modifier.width(Space.s))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text("$n · ${n * 100 / total}%", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
