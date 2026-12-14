@file:OptIn(ExperimentalMaterial3Api::class)

package com.recall.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.sp
import com.recall.app.ui.components.ListPanel
import com.recall.app.ui.components.Panel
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
    val update by vm.update.collectAsStateWithLifecycle()
    val download by vm.download.collectAsStateWithLifecycle()
    val actions = rememberTopicActions(vm, today)
    val topics = topicsOrNull ?: return
    val status = LocalStatusColors.current

    val overdue = topics.filter { it.nextDue < today }
    val dueToday = topics.filter { it.nextDue == today }
    val upcoming = topics.filter { it.nextDue in (today + 1)..(today + 7) }
    val doneToday = revisions.count { it.doneOn == today }
    val pending = overdue.size + dueToday.size
    val total = doneToday + pending
    val ladderProgress = if (topics.isEmpty()) 0f
    else topics.sumOf { it.stage.coerceAtMost(RevisionEngine.LADDER_SIZE) }.toFloat() / (topics.size * RevisionEngine.LADDER_SIZE)
    val subjects = topics.map { it.exam.trim().lowercase() to it.subject.trim().lowercase() }.distinct().size

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + Space.xl),
        verticalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        // ---------- Header ----------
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
                Spacer(Modifier.height(Space.xs))
                Text("${greeting()}.", style = MaterialTheme.typography.headlineMedium)
            }
        }

        update?.let { u ->
            item {
                Panel(Modifier.padding(horizontal = Space.l), onClick = { vm.openUpdate(u) }) {
                    Text("UPDATE AVAILABLE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(Space.xs))
                    Text("RECALL ${u.versionName} is ready", style = MaterialTheme.typography.titleMedium)
                    val pct = download
                    if (pct != null) {
                        Spacer(Modifier.height(Space.s))
                        LinearProgressIndicator(
                            progress = { pct / 100f },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            strokeCap = StrokeCap.Round,
                            gapSize = 0.dp,
                            drawStopIndicator = {},
                        )
                        Spacer(Modifier.height(Space.xs))
                        Text("Downloading… $pct%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text(
                            "Tap to update. Android will ask you to confirm — your data is kept.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item { NotificationBanner() }

        // ---------- Hero: what to do today ----------
        item {
            Panel(Modifier.padding(horizontal = Space.l), contentPadding = Space.xl) {
                Text("TODAY'S REVISION", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(Space.s))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        pending.toString(),
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 56.sp, lineHeight = 58.sp),
                        color = if (overdue.isNotEmpty()) status.overdue else MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.width(Space.m))
                    Text(
                        when {
                            topics.isEmpty() -> "Nothing to revise yet"
                            pending == 0 && doneToday > 0 -> "All done for today"
                            pending == 0 -> "You're all caught up"
                            pending == 1 -> "topic to revise"
                            else -> "topics to revise"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
                Spacer(Modifier.height(Space.l))
                LinearProgressIndicator(
                    progress = { if (total == 0) (if (topics.isEmpty()) 0f else 1f) else doneToday.toFloat() / total },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = status.done,
                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
                Spacer(Modifier.height(Space.s))
                Text(
                    if (total == 0) "No revisions scheduled for today" else "$doneToday of $total done today",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // ---------- Quick stats ----------
        item {
            Row(
                Modifier.padding(horizontal = Space.l),
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                StatTile("Overdue", overdue.size.toString(), if (overdue.isNotEmpty()) status.overdue else MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                StatTile("Due today", dueToday.size.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                StatTile("Next 7 days", upcoming.size.toString(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
            }
        }

        if (topics.isEmpty()) {
            item {
                Panel(Modifier.padding(horizontal = Space.l)) {
                    EmptyState(
                        title = "Add the first topic you finished",
                        body = "Enter a topic the day you complete it. RECALL plans every revision for you — Day 1, 3, 5, 8 … and then for life.",
                        action = { TextButton(onClick = onAdd) { Text("Add a topic") } },
                    )
                }
            }
            return@LazyColumn
        }

        // ---------- Lists ----------
        if (overdue.isNotEmpty()) {
            item { BlockTitle("Overdue", overdue.size, "Revise these first", status.overdue) }
            item {
                ListPanel {
                    overdue.forEachIndexed { i, t ->
                        TopicRow(
                            t, today, onOpen = { onOpenTopic(t.id) },
                            onRevised = { actions.revise(t) },
                            onSnooze = { d -> vm.snooze(t.id, d) },
                            onReschedule = { actions.reschedule(t) },
                        )
                        if (i < overdue.lastIndex) Hairline()
                    }
                }
            }
        }

        item { BlockTitle("Due today", dueToday.size, null, MaterialTheme.colorScheme.primary) }
        item {
            ListPanel {
                if (dueToday.isEmpty()) {
                    Text(
                        if (overdue.isEmpty()) "Nothing new is due today." else "Nothing new today — clear the overdue list above.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(Space.gutter),
                    )
                } else {
                    dueToday.forEachIndexed { i, t ->
                        TopicRow(
                            t, today, onOpen = { onOpenTopic(t.id) },
                            onRevised = { actions.revise(t) },
                            onSnooze = { d -> vm.snooze(t.id, d) },
                            onReschedule = { actions.reschedule(t) },
                        )
                        if (i < dueToday.lastIndex) Hairline()
                    }
                }
            }
        }

        item { BlockTitle("Coming up", upcoming.size, "Next 7 days", MaterialTheme.colorScheme.onSurfaceVariant) }
        item {
            ListPanel {
                if (upcoming.isEmpty()) {
                    Text(
                        "No revisions in the coming week.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(Space.gutter),
                    )
                } else {
                    upcoming.forEachIndexed { i, t ->
                        TopicRow(t, today, onOpen = { onOpenTopic(t.id) }, onReschedule = { actions.reschedule(t) }, onSnooze = null)
                        if (i < upcoming.lastIndex) Hairline()
                    }
                }
            }
        }

        // ---------- Overview ----------
        item { BlockTitle("Overview", null, null, MaterialTheme.colorScheme.onSurfaceVariant) }
        item {
            Panel(Modifier.padding(horizontal = Space.l)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.l)) {
                    StatBlock(topics.size.toString(), "Topics tracked", Modifier.weight(1f))
                    StatBlock(subjects.toString(), "Subjects", Modifier.weight(1f))
                    StatBlock(revisions.size.toString(), "Revisions done", Modifier.weight(1f))
                }
                Spacer(Modifier.height(Space.l))
                Row {
                    Text(
                        "Ladder progress, all topics",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text("${(ladderProgress * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(Space.s))
                LinearProgressIndicator(
                    progress = { ladderProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
            }
        }
    }
}

private fun greeting(): String {
    val h = java.time.LocalTime.now().hour
    return when {
        h < 12 -> "Good morning"
        h < 17 -> "Good afternoon"
        else -> "Good evening"
    }
}

/** Section title above a panel: coloured dot, name, count and an optional hint. */
@Composable
fun BlockTitle(title: String, count: Int?, hint: String?, dot: Color) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = Space.gutter, end = Space.gutter, top = Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).background(dot, CircleShape))
        Spacer(Modifier.width(Space.s))
        Text(title, style = MaterialTheme.typography.titleSmall)
        if (count != null) {
            Spacer(Modifier.width(Space.s))
            Text(count.toString(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.weight(1f))
        if (hint != null) {
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun StatTile(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Panel(modifier, contentPadding = Space.m) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = valueColor)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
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
