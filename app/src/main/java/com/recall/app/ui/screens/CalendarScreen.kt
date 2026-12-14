package com.recall.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.recall.app.ui.Fmt
import com.recall.app.ui.RecallViewModel
import com.recall.app.ui.components.Hairline
import com.recall.app.ui.components.SectionHeader
import com.recall.app.ui.components.TopicRow
import com.recall.app.ui.theme.LocalStatusColors
import com.recall.app.ui.theme.Space
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun CalendarScreen(vm: RecallViewModel, contentPadding: PaddingValues, onOpenTopic: (Long) -> Unit) {
    val topicsOrNull by vm.activeTopics.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val actions = rememberTopicActions(vm, today)
    val todayDate = LocalDate.ofEpochDay(today)
    var monthOffset by rememberSaveable { mutableStateOf(0) }
    var selected by rememberSaveable { mutableStateOf(today) }
    val topics = topicsOrNull ?: return
    val status = LocalStatusColors.current

    val month = YearMonth.from(todayDate).plusMonths(monthOffset.toLong())
    // Overdue topics are shown on today, because that is when they need attention.
    val byDay = topics.groupBy { maxOf(it.nextDue, today) }
    val selectedTopics = byDay[selected].orEmpty()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + Space.xl),
    ) {
        item {
            Column(
                Modifier
                    .statusBarsPadding()
                    .padding(start = Space.gutter, end = Space.s, top = Space.xl),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Fmt.month(month.atDay(1)), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { monthOffset-- }) { Icon(Icons.Outlined.ChevronLeft, contentDescription = "Previous month") }
                    IconButton(onClick = { monthOffset++ }) { Icon(Icons.Outlined.ChevronRight, contentDescription = "Next month") }
                }
                if (monthOffset != 0 || selected != today) {
                    TextButton(onClick = { monthOffset = 0; selected = today }, contentPadding = PaddingValues(0.dp)) { Text("Back to today") }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = Space.m)) {
                Row(Modifier.fillMaxWidth()) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                        Text(
                            d,
                            modifier = Modifier.weight(1f).padding(vertical = Space.s),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                val first = month.atDay(1)
                val lead = first.dayOfWeek.value - 1 // Monday = 0
                val cells = lead + month.lengthOfMonth()
                val rows = (cells + 6) / 7
                for (r in 0 until rows) {
                    Row(Modifier.fillMaxWidth()) {
                        for (c in 0 until 7) {
                            val index = r * 7 + c
                            val dayNum = index - lead + 1
                            Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                                if (dayNum in 1..month.lengthOfMonth()) {
                                    val epoch = month.atDay(dayNum).toEpochDay()
                                    val count = byDay[epoch]?.size ?: 0
                                    val isToday = epoch == today
                                    val isSelected = epoch == selected
                                    val hasOverdue = isToday && topics.any { it.nextDue < today }
                                    DayCell(
                                        day = dayNum,
                                        count = count,
                                        isToday = isToday,
                                        isSelected = isSelected,
                                        isPast = epoch < today,
                                        dotColor = if (hasOverdue) status.overdue else MaterialTheme.colorScheme.primary,
                                        onClick = { selected = epoch },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            SectionHeader(
                when (selected) {
                    today -> "Today"
                    today + 1 -> "Tomorrow"
                    else -> Fmt.date(selected, today)
                },
                count = selectedTopics.size,
            )
        }
        if (selectedTopics.isEmpty()) {
            item {
                Text(
                    if (selected < today) "Past days show nothing — completed revisions are in each topic's timeline."
                    else "No revisions scheduled.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Space.gutter, vertical = Space.s),
                )
            }
        } else {
            items(selectedTopics, key = { it.id }) { t ->
                val due = t.nextDue <= today
                TopicRow(
                    t, today, onOpen = { onOpenTopic(t.id) },
                    onRevised = if (due) ({ actions.revise(t) }) else null,
                    onReschedule = { actions.reschedule(t) },
                    onSnooze = if (due) ({ d: Int -> vm.snooze(t.id, d) }) else null,
                )
                Hairline()
            }
        }
    }
}

@Composable
private fun DayCell(
    day: Int,
    count: Int,
    isToday: Boolean,
    isSelected: Boolean,
    isPast: Boolean,
    dotColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val bg = if (isSelected) scheme.primary else androidx.compose.ui.graphics.Color.Transparent
    val fg = when {
        isSelected -> scheme.onPrimary
        isPast -> scheme.onSurfaceVariant.copy(alpha = 0.5f)
        else -> scheme.onSurface
    }
    Column(
        Modifier
            .padding(3.dp)
            .fillMaxSize()
            .background(bg, CircleShape)
            .then(if (isToday && !isSelected) Modifier.border(1.dp, scheme.primary, CircleShape) else Modifier)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Day $day, ${Fmt.plural(count, "revision")}" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            day.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
            color = fg,
        )
        Spacer(Modifier.height(2.dp))
        if (count > 0) {
            Box(Modifier.size(if (count >= 5) 6.dp else 4.dp).background(if (isSelected) scheme.onPrimary else dotColor, CircleShape))
        } else {
            Spacer(Modifier.size(4.dp))
        }
    }
}
