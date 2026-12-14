@file:OptIn(ExperimentalMaterial3Api::class)

package com.recall.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.recall.app.data.TopicEntity
import com.recall.app.domain.RevisionEngine
import com.recall.app.ui.Fmt
import com.recall.app.ui.RecallViewModel
import com.recall.app.ui.SystemSettings
import com.recall.app.ui.components.DayPickerDialog
import com.recall.app.ui.components.EmptyState
import com.recall.app.ui.components.Hairline
import com.recall.app.ui.components.RecallSheet
import com.recall.app.ui.components.SectionHeader
import com.recall.app.ui.components.StatBlock
import com.recall.app.ui.components.TopicRow
import com.recall.app.ui.theme.LocalStatusColors
import com.recall.app.ui.theme.Space
import java.time.LocalDate

/** Shared state for the Revised / Reschedule flows, used by Home, Calendar and Detail. */
class TopicActions(
    val revise: (TopicEntity) -> Unit,
    val reschedule: (TopicEntity) -> Unit,
)

@Composable
fun rememberTopicActions(vm: RecallViewModel, today: Long): TopicActions {
    var revising by remember { mutableStateOf<TopicEntity?>(null) }
    var rescheduling by remember { mutableStateOf<TopicEntity?>(null) }

    revising?.let { t ->
        RecallSheet(
            topic = t,
            today = today,
            onDismiss = { revising = null },
            onPick = { r ->
                vm.markRevised(t.id, r)
                revising = null
            },
        )
    }
    rescheduling?.let { t ->
        DayPickerDialog(
            initial = maxOf(t.nextDue, today + 1),
            today = today,
            allowPast = false,
            allowFuture = true,
            onDismiss = { rescheduling = null },
            onPick = { d ->
                vm.reschedule(t.id, d)
                rescheduling = null
            },
        )
    }
    return remember(vm) { TopicActions(revise = { revising = it }, reschedule = { rescheduling = it }) }
}

@Composable
fun HomeScreen(vm: RecallViewModel, contentPadding: PaddingValues, onOpenTopic: (Long) -> Unit, onAdd: () -> Unit) {
    val topicsOrNull by vm.activeTopics.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val revisions by vm.revisions.collectAsStateWithLifecycle()
    val actions = rememberTopicActions(vm, today)
    val topics = topicsOrNull ?: return
    val status = LocalStatusColors.current

    val overdue = topics.filter { it.nextDue < today }
    val dueToday = topics.filter { it.nextDue == today }
    val upcoming = topics.filter { it.nextDue in (today + 1)..(today + 7) }
    val doneToday = revisions.count { it.doneOn == today }
    val pending = overdue.size + dueToday.size
    val ladderProgress = if (topics.isEmpty()) 0f
    else topics.sumOf { it.stage.coerceAtMost(RevisionEngine.LADDER_SIZE) }.toFloat() / (topics.size * RevisionEngine.LADDER_SIZE)

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 88.dp),
    ) {
        item {
            Column(
                Modifier
                    .statusBarsPadding()
                    .padding(start = Space.gutter, end = Space.gutter, top = Space.xl),
            ) {
                Text(
                    Fmt.longDate(LocalDate.ofEpochDay(today)).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Space.s))
                Text(
                    when {
                        topics.isEmpty() -> "Nothing to remember yet."
                        pending == 0 -> "You're all caught up."
                        else -> "${Fmt.plural(pending, "topic")} to revise today."
                    },
                    style = MaterialTheme.typography.headlineMedium,
                )
                if (pending > 0 || doneToday > 0) {
                    Spacer(Modifier.height(Space.s))
                    val parts = buildList {
                        if (overdue.isNotEmpty()) add("${overdue.size} overdue")
                        if (dueToday.isNotEmpty()) add("${dueToday.size} due today")
                        if (doneToday > 0) add("$doneToday done")
                    }
                    Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(Space.m))
                    val total = doneToday + pending
                    LinearProgressIndicator(
                        progress = { if (total == 0) 0f else doneToday.toFloat() / total },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = status.done,
                        trackColor = MaterialTheme.colorScheme.outlineVariant,
                        drawStopIndicator = {},
                    )
                }
            }
        }

        item { NotificationBanner() }

        if (topics.isEmpty()) {
            item {
                EmptyState(
                    title = "Add the first topic you finished",
                    body = "Enter a topic the day you complete it. RECALL plans every revision for you — Day 1, 3, 5, 8 … and then for life.",
                    action = { TextButton(onClick = onAdd) { Text("Add a topic") } },
                )
            }
            return@LazyColumn
        }

        if (overdue.isNotEmpty()) {
            item { SectionHeader("Overdue", count = overdue.size) }
            items(overdue, key = { "o${it.id}" }) { t ->
                TopicRow(
                    t, today, onOpen = { onOpenTopic(t.id) },
                    onRevised = { actions.revise(t) },
                    onSnooze = { d -> vm.snooze(t.id, d) },
                    onReschedule = { actions.reschedule(t) },
                )
                Hairline()
            }
        }

        item { SectionHeader("Today", count = dueToday.size) }
        if (dueToday.isEmpty()) {
            item {
                Text(
                    if (overdue.isEmpty()) "Nothing due today." else "Nothing new today — clear the overdue list above.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Space.gutter, vertical = Space.s),
                )
            }
        } else {
            items(dueToday, key = { "t${it.id}" }) { t ->
                TopicRow(
                    t, today, onOpen = { onOpenTopic(t.id) },
                    onRevised = { actions.revise(t) },
                    onSnooze = { d -> vm.snooze(t.id, d) },
                    onReschedule = { actions.reschedule(t) },
                )
                Hairline()
            }
        }

        item { SectionHeader("Next 7 days", count = upcoming.size) }
        if (upcoming.isEmpty()) {
            item {
                Text(
                    "No revisions in the coming week.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Space.gutter, vertical = Space.s),
                )
            }
        } else {
            items(upcoming, key = { "u${it.id}" }) { t ->
                TopicRow(t, today, onOpen = { onOpenTopic(t.id) }, onReschedule = { actions.reschedule(t) }, onSnooze = null)
                Hairline()
            }
        }

        item { SectionHeader("Overview") }
        item {
            Column(Modifier.padding(horizontal = Space.gutter, vertical = Space.s)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.l)) {
                    StatBlock(topics.size.toString(), "Topics tracked", Modifier.weight(1f))
                    StatBlock(revisions.size.toString(), "Revisions done", Modifier.weight(1f))
                    StatBlock(
                        pending.toString(), "Pending", Modifier.weight(1f),
                        valueColor = if (overdue.isNotEmpty()) status.overdue else MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.height(Space.l))
                Text(
                    "Ladder progress across all topics · ${(ladderProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Space.s))
                LinearProgressIndicator(
                    progress = { ladderProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                    drawStopIndicator = {},
                )
            }
        }
    }
}

/** Calm, dismissible-by-fixing banner shown only when notifications are blocked. */
@Composable
private fun NotificationBanner() {
    val context = LocalContext.current
    var ok by remember { mutableStateOf(SystemSettings.notificationsEnabled(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { ok = SystemSettings.notificationsEnabled(context) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        ok = SystemSettings.notificationsEnabled(context)
    }
    if (ok) return
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Space.gutter, end = Space.gutter, top = Space.l),
    ) {
        Row(Modifier.padding(start = Space.l, end = Space.xs, top = Space.s, bottom = Space.s)) {
            Column(Modifier.weight(1f).padding(vertical = Space.s)) {
                Text("Reminders are off", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(
                    "Allow notifications so RECALL can tell you what to revise each day.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            TextButton(onClick = {
                if (Build.VERSION.SDK_INT >= 33 && !SystemSettings.notificationPermissionGranted(context)) {
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    SystemSettings.openNotificationSettings(context)
                }
            }) { Text("Allow") }
        }
    }
}
