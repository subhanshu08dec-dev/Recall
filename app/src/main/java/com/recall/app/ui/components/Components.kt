@file:OptIn(ExperimentalMaterial3Api::class)

package com.recall.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.recall.app.data.TopicEntity
import com.recall.app.data.contextLine
import com.recall.app.data.nextRevisionNumber
import com.recall.app.data.schedule
import com.recall.app.domain.Recall
import com.recall.app.domain.RevisionEngine
import com.recall.app.ui.Fmt
import com.recall.app.ui.theme.LocalStatusColors
import com.recall.app.ui.theme.Space

const val MILLIS_PER_DAY = 86_400_000L

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = Space.gutter, end = Space.gutter, top = Space.xl, bottom = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (count != null) {
            Spacer(Modifier.width(Space.s))
            Text(
                count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
        }
        Spacer(Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
fun Hairline(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier.padding(start = Space.gutter), thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
}

/** Colour and words for where a topic stands today. */
@Composable
fun statusOf(topic: TopicEntity, today: Long): Pair<String, Color> {
    val s = LocalStatusColors.current
    val late = today - topic.nextDue
    return when {
        topic.archived -> "Archived" to s.muted
        late > 0 -> (if (late == 1L) "1 day overdue" else "$late days overdue") to s.overdue
        late == 0L -> "Due today" to s.due
        else -> "Next ${Fmt.phrase(topic.nextDue, today)}" to s.muted
    }
}

/**
 * The central list row used everywhere a topic appears.
 * A thin coloured rail carries status, so rows stay calm without heavy cards.
 */
@Composable
fun TopicRow(
    topic: TopicEntity,
    today: Long,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    onRevised: (() -> Unit)? = null,
    onSnooze: ((Int) -> Unit)? = null,
    onReschedule: (() -> Unit)? = null,
) {
    val (statusText, statusColor) = statusOf(topic, today)
    val railColor = if (topic.nextDue <= today && !topic.archived) statusColor else MaterialTheme.colorScheme.outlineVariant
    var menu by remember { mutableStateOf(false) }

    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(start = Space.gutter, end = Space.xs, top = Space.m, bottom = Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(3.dp)
                .height(40.dp)
                .background(railColor, RoundedCornerShape(2.dp)),
        )
        Spacer(Modifier.width(Space.m))
        Column(Modifier.weight(1f)) {
            Text(
                topic.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = listOf(topic.contextLine, "Revision ${topic.nextRevisionNumber}").filter { it.isNotBlank() }.joinToString(" · ")
            Text(
                meta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(Space.xxs))
            Text(statusText, style = MaterialTheme.typography.labelMedium, color = statusColor)
        }
        if (onRevised != null) {
            Spacer(Modifier.width(Space.s))
            FilledTonalButton(
                onClick = onRevised,
                contentPadding = PaddingValues(start = 12.dp, end = 14.dp),
                modifier = Modifier
                    .height(36.dp)
                    .semantics { contentDescription = "Mark ${topic.name} as revised" },
            ) {
                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Revised", style = MaterialTheme.typography.labelLarge)
            }
        }
        if (onSnooze != null || onReschedule != null) {
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(
                        Icons.Outlined.MoreVert,
                        contentDescription = "More actions for ${topic.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    if (onSnooze != null) {
                        DropdownMenuItem(
                            text = { Text("Snooze 1 day") },
                            leadingIcon = { Icon(Icons.Outlined.Snooze, null) },
                            onClick = { menu = false; onSnooze(1) },
                        )
                        DropdownMenuItem(
                            text = { Text("Snooze 3 days") },
                            leadingIcon = { Icon(Icons.Outlined.Snooze, null) },
                            onClick = { menu = false; onSnooze(3) },
                        )
                    }
                    if (onReschedule != null) {
                        DropdownMenuItem(
                            text = { Text("Reschedule…") },
                            leadingIcon = { Icon(Icons.Outlined.Event, null) },
                            onClick = { menu = false; onReschedule() },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("View history") },
                        leadingIcon = { Icon(Icons.Outlined.History, null) },
                        onClick = { menu = false; onOpen() },
                    )
                }
            }
        }
    }
}

@Composable
fun StatBlock(value: String, label: String, modifier: Modifier = Modifier, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = valueColor)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = Space.xxl, vertical = Space.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (action != null) {
            Spacer(Modifier.height(Space.s))
            action()
        }
    }
}

/** Bottom sheet that asks for recall quality and shows exactly when the topic will return for each answer. */
@Composable
fun RecallSheet(topic: TopicEntity, today: Long, onDismiss: () -> Unit, onPick: (Recall) -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val status = LocalStatusColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier
                .padding(horizontal = Space.gutter)
                .padding(bottom = Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            Text("How well did you remember it?", style = MaterialTheme.typography.titleLarge)
            Text(
                "${topic.name} · Revision ${topic.nextRevisionNumber}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Space.s))
            val options = listOf(
                Triple(Recall.FORGOT, "Forgot", "Very difficult to recall") to status.overdue,
                Triple(Recall.PARTIAL, "Partially", "Some gaps or hesitation") to status.partial,
                Triple(Recall.EASY, "Easily", "Clear, confident recall") to status.done,
            )
            for ((opt, color) in options) {
                val (recall, title, hint) = opt
                val next = RevisionEngine.review(topic.schedule, recall, today).nextDue
                Surface(
                    onClick = { onPick(recall) },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(Space.l), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .background(color, CircleShape),
                        )
                        Spacer(Modifier.width(Space.l))
                        Column(Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleMedium)
                            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            "Next ${Fmt.phrase(next, today)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DayPickerDialog(
    initial: Long,
    today: Long,
    allowPast: Boolean,
    allowFuture: Boolean,
    onDismiss: () -> Unit,
    onPick: (Long) -> Unit,
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial * MILLIS_PER_DAY,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val d = Math.floorDiv(utcTimeMillis, MILLIS_PER_DAY)
                return (allowPast || d >= today) && (allowFuture || d <= today)
            }
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { state.selectedDateMillis?.let { onPick(Math.floorDiv(it, MILLIS_PER_DAY)) } },
                enabled = state.selectedDateMillis != null,
            ) { Text("Set date") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        DatePicker(state = state)
    }
}

@Composable
fun TimePickerDialog(hour: Int, minute: Int, onDismiss: () -> Unit, onPick: (Int, Int) -> Unit) {
    val state = rememberTimePickerState(initialHour = hour, initialMinute = minute, is24Hour = false)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Daily reminder time") },
        text = { TimePicker(state = state) },
        confirmButton = { TextButton(onClick = { onPick(state.hour, state.minute) }) { Text("Set") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    body: String,
    confirm: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    destructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirm, color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
