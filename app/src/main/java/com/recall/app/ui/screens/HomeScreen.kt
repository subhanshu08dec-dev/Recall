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
import com.recall.app.ui.components.StatBlock
import com.recall.app.ui.components.TopicRow
import com.recall.app.ui.theme.LocalStatusColors
import com.recall.app.domain.Recall
import com.recall.app.ui.theme.Space
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.style.TextOverflow
import com.recall.app.data.nextRevisionNumber
import com.recall.app.ui.RevisionGroup
import com.recall.app.ui.buildRevisionGroups
import com.recall.app.ui.lectureTitle
import java.time.LocalDate

/** Shared state for the Revised / Reschedule flows, used by Home, Calendar and Detail. */
class TopicActions(
    val revise: (TopicEntity) -> Unit,
    val reschedule: (TopicEntity) -> Unit,
)

@Composable
fun rememberTopicActions(vm: RecallViewModel, today: Long): TopicActions {
    var rescheduling by remember { mutableStateOf<TopicEntity?>(null) }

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
    // One tap: the revision is recorded and the next one is scheduled on the lifetime ladder.
    return remember(vm) { TopicActions(revise = { vm.markRevised(it.id, Recall.EASY) }, reschedule = { rescheduling = it }) }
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
    val dueNow = topics.filter { it.nextDue <= today }
    val doneToday = revisions.count { it.doneOn == today }
    val pending = dueNow.size
    val total = doneToday + pending
    val groups = buildRevisionGroups(topics, today)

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

        if (topics.isEmpty()) {
            item {
                Panel(Modifier.padding(horizontal = Space.l)) {
                    EmptyState(
                        title = "Add the first topic you finished",
                        body = "Enter a subject, chapter and topic the day you finish it. RECALL plans every revision for you — and keeps going for life.",
                        action = { TextButton(onClick = onAdd) { Text("Add a topic") } },
                    )
                }
            }
            return@LazyColumn
        }

        // ---------- Revision cards: Subject → Chapter → lectures ----------
        if (groups.isEmpty()) {
            item {
                Panel(Modifier.padding(horizontal = Space.l)) {
                    EmptyState(
                        title = "Nothing to revise",
                        body = "Your next revision will appear here on the day it is due.",
                    )
                }
            }
        } else {
            item { BlockTitle("To revise", groups.sumOf { it.topics.size }, null, status.due) }
            items(groups, key = { it.key }) { g ->
                RevisionCard(
                    group = g,
                    today = today,
                    onOpen = onOpenTopic,
                    onRevise = { t -> vm.markRevised(t.id, Recall.EASY) },
                    onReviseAll = { vm.markAllRevised(g.topics.map { it.id }) },
                )
            }
        }
    }
}

/**
 * One revision card per chapter: "Lecture 2, 3, 4, 5" / "Indus Valley Civilization · History"
 * with a status badge. Tap the card to see and mark the lectures one by one.
 */
@Composable
private fun RevisionCard(
    group: RevisionGroup,
    today: Long,
    onOpen: (Long) -> Unit,
    onRevise: (TopicEntity) -> Unit,
    onReviseAll: () -> Unit,
) {
    val status = LocalStatusColors.current
    var open by rememberSaveable(group.key) { mutableStateOf(false) }
    val overdue = group.topics.count { it.nextDue < today }
    val badgeColor = if (overdue > 0) status.overdue else status.due
    val badge = if (overdue > 0) "Overdue" else "Revision Pending"
    val single = group.topics.size == 1

    Panel(Modifier.padding(horizontal = Space.l), contentPadding = 0.dp) {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable { open = !open }
                .padding(Space.l),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(lectureTitle(group.topics.map { it.name }), style = MaterialTheme.typography.titleLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(Space.xs))
                    Text(
                        "${group.chapter} · ${group.subject}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!single) {
                    Icon(
                        if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = if (open) "Hide lectures" else "Show lectures",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(Space.m))
            Text(
                badge,
                style = MaterialTheme.typography.labelMedium,
                color = badgeColor,
                modifier = Modifier
                    .background(badgeColor.copy(alpha = 0.14f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
            Spacer(Modifier.height(Space.m))
            Button(
                onClick = { if (single) onRevise(group.topics.first()) else onReviseAll() },
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(Space.s))
                Text(if (single) "Mark as revised" else "Mark all revised")
            }
        }
        AnimatedVisibility(visible = open && !single) {
            Column(Modifier.padding(bottom = Space.xs)) {
                group.topics.forEach { t ->
                    Hairline()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onOpen(t.id) }
                            .padding(start = Space.l, end = Space.xs, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(t.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val late = today - t.nextDue
                            Text(
                                "Revision ${t.nextRevisionNumber}" + if (late > 0) " · ${Fmt.plural(late.toInt(), "day")} overdue" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (late > 0) status.overdue else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onRevise(t) }) {
                            Icon(Icons.Outlined.Check, contentDescription = "Mark ${t.name} as revised", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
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
