@file:OptIn(ExperimentalMaterial3Api::class)

package com.recall.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.recall.app.data.TopicEntity
import com.recall.app.data.nextRevisionNumber
import com.recall.app.domain.RevisionEngine
import com.recall.app.ui.Fmt
import com.recall.app.ui.RecallViewModel
import com.recall.app.ui.components.EmptyState
import com.recall.app.ui.components.Hairline
import com.recall.app.ui.components.ListPanel
import com.recall.app.ui.components.Panel
import com.recall.app.ui.components.TopicRow
import com.recall.app.ui.theme.LocalStatusColors
import com.recall.app.ui.theme.Space

private fun label(s: String, fallback: String) = s.trim().ifBlank { fallback }

@Composable
fun TopicsScreen(vm: RecallViewModel, contentPadding: PaddingValues, onOpenTopic: (Long) -> Unit) {
    val all by vm.allTopics.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var bySubject by rememberSaveable { mutableStateOf(true) }
    var exam by rememberSaveable { mutableStateOf<String?>(null) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    val topics = all ?: return

    val pool = topics.filter { it.archived == showArchived }
    val exams = pool.map { label(it.exam, "Other") }.distinct().sortedBy { it.lowercase() }
    val filtered = pool.filter { exam == null || label(it.exam, "Other") == exam }
    val q = query.trim()
    val searching = q.isNotEmpty()
    val results = if (!searching) emptyList() else filtered.filter { t ->
        listOf(t.name, t.exam, t.subject, t.chapter, t.notes).any { it.contains(q, ignoreCase = true) }
    }.sortedBy { it.name.lowercase() }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + Space.xl),
        verticalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        item {
            Column(
                Modifier
                    .statusBarsPadding()
                    .padding(start = Space.gutter, end = Space.gutter, top = Space.xl),
            ) {
                Text("My Topics", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(Space.xs))
                Text(
                    "${Fmt.plural(topics.count { !it.archived }, "active topic")} · ${topics.count { it.archived }} archived",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Space.l))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search topics, subjects, notes") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, contentDescription = "Clear search") }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                )
                Spacer(Modifier.height(Space.m))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = bySubject,
                        onClick = { bySubject = true },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    ) { Text("By subject") }
                    SegmentedButton(
                        selected = !bySubject,
                        onClick = { bySubject = false },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    ) { Text("All topics") }
                }
            }
        }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = Space.gutter),
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                item {
                    FilterChip(
                        selected = exam == null,
                        onClick = { exam = null },
                        label = { Text("All exams") },
                    )
                }
                items(exams) { e ->
                    FilterChip(
                        selected = exam == e,
                        onClick = { exam = if (exam == e) null else e },
                        label = { Text(e) },
                    )
                }
                item {
                    FilterChip(
                        selected = showArchived,
                        onClick = { showArchived = !showArchived; exam = null },
                        label = { Text("Archived") },
                    )
                }
            }
        }

        when {
            topics.isEmpty() || filtered.isEmpty() || (searching && results.isEmpty()) -> item {
                Panel(Modifier.padding(horizontal = Space.l)) {
                    EmptyState(
                        title = when {
                            topics.isEmpty() -> "No topics yet"
                            searching -> "No matches"
                            showArchived -> "Nothing archived"
                            else -> "Nothing here"
                        },
                        body = when {
                            topics.isEmpty() -> "Tap “Add topic” after you finish studying something."
                            searching -> "Try a different word or clear the filters."
                            showArchived -> "Archived topics keep their full history but stop sending reminders."
                            else -> "Try another exam filter."
                        },
                    )
                }
            }

            searching || !bySubject -> {
                val list = if (searching) results else filtered.sortedWith(
                    compareBy({ it.exam.lowercase() }, { it.subject.lowercase() }, { it.chapter.lowercase() }, { it.name.lowercase() }),
                )
                item {
                    ListPanel {
                        list.forEachIndexed { i, t ->
                            TopicRow(t, today, onOpen = { onOpenTopic(t.id) })
                            if (i < list.lastIndex) Hairline()
                        }
                    }
                }
            }

            else -> {
                // ---------- Subject dashboard ----------
                val subjectCount = filtered.map { label(it.exam, "Other") to label(it.subject, "General") }.distinct().size
                item {
                    Row(Modifier.padding(horizontal = Space.l), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        StatTile("Exams", filtered.map { label(it.exam, "Other") }.distinct().size.toString(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                        StatTile("Subjects", subjectCount.toString(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                        StatTile("Topics", filtered.size.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    }
                }
                val byExam = filtered.groupBy { label(it.exam, "Other") }.entries.sortedBy { it.key.lowercase() }
                byExam.forEach { (examName, examTopics) ->
                    val dueInExam = examTopics.count { !it.archived && it.nextDue <= today }
                    item(key = "exam-$examName") {
                        BlockTitle(
                            examName,
                            examTopics.size,
                            if (dueInExam > 0) "$dueInExam due" else null,
                            if (dueInExam > 0) LocalStatusColors.current.overdue else MaterialTheme.colorScheme.primary,
                        )
                    }
                    val bySubjectMap = examTopics.groupBy { label(it.subject, "General") }.entries.sortedBy { it.key.lowercase() }
                    bySubjectMap.forEach { (subjectName, subjectTopics) ->
                        val key = "$examName/$subjectName"
                        item(key = key) {
                            SubjectCard(
                                subject = subjectName,
                                topics = subjectTopics,
                                today = today,
                                expanded = expanded[key] == true,
                                onToggle = { expanded[key] = expanded[key] != true },
                                onOpenTopic = onOpenTopic,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectCard(
    subject: String,
    topics: List<TopicEntity>,
    today: Long,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenTopic: (Long) -> Unit,
) {
    val status = LocalStatusColors.current
    val due = topics.count { !it.archived && it.nextDue <= today }
    val revisions = topics.sumOf { it.totalRevisions }
    val progress = topics.sumOf { it.stage.coerceAtMost(RevisionEngine.LADDER_SIZE) }.toFloat() /
        (topics.size * RevisionEngine.LADDER_SIZE).coerceAtLeast(1)
    val lastStudied = topics.maxOfOrNull { it.lastRevisedOn ?: it.completedOn }
    val chapters = topics.groupBy { label(it.chapter, "General") }.entries.sortedBy { it.key.lowercase() }

    Panel(Modifier.padding(horizontal = Space.l), contentPadding = 0.dp) {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(Space.l),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(subject, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOf(
                            Fmt.plural(topics.size, "topic"),
                            Fmt.plural(chapters.size, "chapter"),
                            Fmt.plural(revisions, "revision"),
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (due > 0) {
                    Text(
                        "$due due",
                        style = MaterialTheme.typography.labelMedium,
                        color = status.overdue,
                        modifier = Modifier
                            .background(status.overdue.copy(alpha = 0.12f), CircleShape)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                    Spacer(Modifier.width(Space.xs))
                }
                Icon(
                    if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "Collapse $subject" else "Show topics in $subject",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(Space.m))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.outlineVariant,
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            Spacer(Modifier.height(Space.xs))
            Row {
                Text(
                    "Ladder ${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (lastStudied != null) {
                    Text(
                        "Last studied ${Fmt.date(lastStudied, today)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(Modifier.padding(bottom = Space.s)) {
                Hairline(Modifier.padding(end = Space.l))
                chapters.forEach { (chapter, list) ->
                    Text(
                        chapter.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = Space.l, end = Space.l, top = Space.m, bottom = Space.xs),
                    )
                    list.sortedBy { it.completedOn }.forEach { t ->
                        CompactTopic(t, today, onClick = { onOpenTopic(t.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactTopic(t: TopicEntity, today: Long, onClick: () -> Unit) {
    val s = LocalStatusColors.current
    val dot: Color = when {
        t.archived -> s.muted
        t.nextDue < today -> s.overdue
        t.nextDue == today -> s.due
        else -> MaterialTheme.colorScheme.outline
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Space.l, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).background(dot, CircleShape))
        Spacer(Modifier.width(Space.m))
        Column(Modifier.weight(1f)) {
            Text(t.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                "Done ${Fmt.date(t.completedOn, today)} · ${Fmt.plural(t.totalRevisions, "revision")}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(Space.s))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                if (t.archived) "Archived" else Fmt.relative(t.nextDue, today),
                style = MaterialTheme.typography.labelMedium,
                color = if (t.nextDue <= today && !t.archived) dot else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                if (RevisionEngine.isMaintenance(t.stage)) "Lifetime" else "Rev ${t.nextRevisionNumber}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
