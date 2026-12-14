@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.recall.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.recall.app.data.LogKind
import com.recall.app.data.RevisionLogEntity
import com.recall.app.data.TopicEntity
import com.recall.app.data.contextLine
import com.recall.app.data.nextRevisionNumber
import com.recall.app.data.schedule
import com.recall.app.domain.Recall
import com.recall.app.domain.RevisionEngine
import com.recall.app.ui.Fmt
import com.recall.app.ui.RecallViewModel
import com.recall.app.ui.components.ConfirmDialog
import com.recall.app.ui.components.Hairline
import com.recall.app.ui.components.Panel
import com.recall.app.ui.components.SectionHeader
import com.recall.app.ui.components.statusOf
import com.recall.app.ui.theme.LocalStatusColors
import com.recall.app.ui.theme.Space

@Composable
fun TopicDetailScreen(vm: RecallViewModel, topicId: Long, onBack: () -> Unit, onEdit: (Long) -> Unit) {
    val flow = remember(topicId) { vm.topic(topicId) }
    val historyFlow = remember(topicId) { vm.history(topicId) }
    val topic by flow.collectAsState(initial = null)
    val history by historyFlow.collectAsState(initial = emptyList())
    val today by vm.today.collectAsStateWithLifecycle()
    val actions = rememberTopicActions(vm, today)
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    val t = topic
                    if (t != null) {
                        IconButton(onClick = { onEdit(t.id) }) { Icon(Icons.Outlined.Edit, contentDescription = "Edit topic") }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, contentDescription = "More") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text(if (t.archived) "Restore from archive" else "Archive") },
                                    leadingIcon = { Icon(if (t.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive, null) },
                                    onClick = { menu = false; vm.setArchived(t.id, !t.archived) },
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete permanently", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                    onClick = { menu = false; confirmDelete = true },
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.9f)),
            )
        },
    ) { padding ->
        val t = topic
        if (t == null) {
            Box(Modifier.fillMaxSize().padding(padding))
            return@Scaffold
        }
        DetailContent(t, history, today, padding, vm, actions)
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete this topic?",
            body = "Its entire revision history will be removed. This cannot be undone. Archive it instead if you only want to stop reminders.",
            confirm = "Delete",
            destructive = true,
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                vm.delete(topicId)
                onBack()
            },
        )
    }
}

@Composable
private fun DetailContent(
    t: TopicEntity,
    history: List<RevisionLogEntity>,
    today: Long,
    padding: PaddingValues,
    vm: RecallViewModel,
    actions: TopicActions,
) {
    val status = LocalStatusColors.current
    val (statusText, statusColor) = statusOf(t, today)
    val recalls = history.filter { it.kind == LogKind.REVISION }.sortedBy { it.id }
    val projection = remember(t) { RevisionEngine.project(t.schedule, 6).drop(1) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + Space.xxl)) {
        item {
            Column(Modifier.padding(horizontal = Space.gutter)) {
                if (t.contextLine.isNotBlank()) {
                    Text(t.contextLine.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(Space.s))
                }
                Text(t.name, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(Space.l))
                Text(
                    if (t.archived) "Archived — reminders paused" else "Revision ${t.nextRevisionNumber} · ${Fmt.fullDate(t.nextDue)}",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(statusText, style = MaterialTheme.typography.bodyMedium, color = statusColor)
                Spacer(Modifier.height(Space.l))
                if (!t.archived) {
                    Button(
                        onClick = { actions.revise(t) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(Space.s))
                        Text(if (t.nextDue > today) "Mark as revised (early)" else "Mark as revised")
                    }
                    Spacer(Modifier.height(Space.s))
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        OutlinedButton(onClick = { vm.snooze(t.id, 1) }, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium) {
                            Text("Snooze 1 day")
                        }
                        OutlinedButton(onClick = { actions.reschedule(t) }, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium) {
                            Text("Reschedule")
                        }
                    }
                } else {
                    OutlinedButton(onClick = { vm.setArchived(t.id, false) }, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
                        Text("Restore to schedule")
                    }
                }
            }
        }

        item { SectionHeader("Journey") }
        item {
            val overdue = RevisionEngine.overdueDays(t.nextDue, today)
            val facts = listOf(
                "Completed" to Fmt.fullDate(t.completedOn),
                "Revisions done" to t.totalRevisions.toString(),
                "Last revised" to (t.lastRevisedOn?.let { Fmt.date(it, today) } ?: "Not yet"),
                "Next revision" to Fmt.date(t.nextDue, today),
                "Stage" to RevisionEngine.stageLabel(t.stage, t.maintenanceInterval),
                "Times forgotten" to t.lapses.toString(),
                "Overdue" to if (overdue > 0 && !t.archived) Fmt.plural(overdue.toInt(), "day") else "—",
                "Tracked for" to Fmt.plural((today - t.completedOn).coerceAtLeast(0).toInt(), "day"),
            )
            Panel(Modifier.padding(horizontal = Space.l)) {
                facts.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth().padding(vertical = Space.s)) {
                        pair.forEach { (label, value) ->
                            Column(Modifier.weight(1f)) {
                                Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(value, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            }
        }

        if (recalls.isNotEmpty()) {
            item { SectionHeader("Recall history", count = recalls.size) }
            item {
                FlowRow(
                    Modifier.padding(horizontal = Space.gutter, vertical = Space.s),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    recalls.forEach { r ->
                        val c = recallColor(r.recall, status.overdue, status.partial, status.done)
                        Box(
                            Modifier
                                .size(14.dp)
                                .background(c, CircleShape)
                                .semantics { contentDescription = "${Fmt.date(r.doneOn, today)}: ${Recall.fromCode(r.recall ?: -1)?.label}" },
                        )
                    }
                }
                Row(Modifier.padding(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(Space.l)) {
                    Legend("Forgot", status.overdue)
                    Legend("Partial", status.partial)
                    Legend("Easy", status.done)
                }
            }
        }

        if (t.notes.isNotBlank()) {
            item { SectionHeader("Notes") }
            item {
                Text(t.notes, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = Space.gutter, vertical = Space.xs))
            }
        }

        if (!t.archived) {
            item { SectionHeader("Ahead, if recalled easily") }
            item {
                Panel(Modifier.padding(horizontal = Space.l)) {
                    projection.forEachIndexed { i, d ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Text("Revision ${t.nextRevisionNumber + i + 1}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(Fmt.date(d, today), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item { SectionHeader("Timeline", count = history.size) }
        items(history, key = { it.id }) { log ->
            TimelineRow(log, today)
            Hairline()
        }
    }
}

private fun recallColor(code: Int?, forgot: Color, partial: Color, easy: Color): Color = when (code) {
    Recall.FORGOT.code -> forgot
    Recall.PARTIAL.code -> partial
    else -> easy
}

@Composable
private fun Legend(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun TimelineRow(log: RevisionLogEntity, today: Long) {
    val status = LocalStatusColors.current
    val (title, color) = when (log.kind) {
        LogKind.REVISION -> {
            val r = Recall.fromCode(log.recall ?: -1)
            "Revised · ${r?.label ?: "—"}" to recallColor(log.recall, status.overdue, status.partial, status.done)
        }
        LogKind.SNOOZE -> "Snoozed" to status.muted
        LogKind.RESCHEDULE -> "Rescheduled" to status.muted
        LogKind.CREATED -> "Completed · Day 0" to MaterialTheme.colorScheme.primary
        else -> "Event" to status.muted
    }
    val late = log.doneOn - log.dueOn
    val detail = buildList {
        if (log.kind == LogKind.REVISION && late > 0) add("${Fmt.plural(late.toInt(), "day")} late")
        add("next ${Fmt.date(log.nextDueAfter, today)}")
    }.joinToString(" · ")
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.gutter, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Spacer(Modifier.width(Space.m))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(Fmt.date(log.doneOn, today), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
