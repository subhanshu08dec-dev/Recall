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
import com.recall.app.ui.NO_CHAPTER
import com.recall.app.ui.NO_SUBJECT
import com.recall.app.ui.NaturalOrder
import com.recall.app.ui.groupByLabel

private fun label(s: String, fallback: String) = s.trim().ifBlank { fallback }

@Composable
fun TopicsScreen(vm: RecallViewModel, contentPadding: PaddingValues, onOpenTopic: (Long) -> Unit) {
    val all by vm.allTopics.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    val topics = all ?: return

    val pool = topics.filter { it.archived == showArchived }
    val q = query.trim()
    val searching = q.isNotEmpty()
    val results = if (!searching) emptyList() else pool.filter { t ->
        listOf(t.name, t.subject, t.chapter, t.notes).any { it.contains(q, ignoreCase = true) }
    }.sortedWith { a, b -> NaturalOrder.compare(a.name, b.name) }
    val subjects = groupByLabel(pool, NO_SUBJECT) { it.subject }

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
                    "${Fmt.plural(topics.count { !it.archived }, "topic")} · ${Fmt.plural(groupByLabel(topics.filter { !it.archived }, NO_SUBJECT) { it.subject }.size, "subject")}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Space.l))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search subject, chapter or topic") },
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
                if (topics.any { it.archived }) {
                    Spacer(Modifier.height(Space.m))
                    FilterChip(
                        selected = showArchived,
                        onClick = { showArchived = !showArchived },
                        label = { Text("Archived (${topics.count { it.archived }})") },
                    )
                }
            }
        }

        when {
            pool.isEmpty() || (searching && results.isEmpty()) -> item {
                Panel(Modifier.padding(horizontal = Space.l)) {
                    EmptyState(
                        title = when {
                            topics.isEmpty() -> "No topics yet"
                            searching -> "No matches"
                            else -> "Nothing archived"
                        },
                        body = when {
                            topics.isEmpty() -> "Tap + after you finish studying something. Topics are filed under their subject and chapter automatically."
                            searching -> "Try a different word."
                            else -> "Archived topics keep their history but stop sending reminders."
                        },
                    )
                }
            }

            searching -> item {
                ListPanel {
                    results.forEachIndexed { i, t ->
                        TopicRow(t, today, onOpen = { onOpenTopic(t.id) })
                        if (i < results.lastIndex) Hairline()
                    }
                }
            }

            else -> items(subjects, key = { it.key }) { subject ->
                SubjectCard(
                    subject = subject.name,
                    topics = subject.items,
                    today = today,
                    expanded = expanded[subject.key] == true,
                    onToggle = { expanded[subject.key] = expanded[subject.key] != true },
                    onOpenTopic = onOpenTopic,
                )
            }
        }
    }
}

/** Subject card: expands into its chapters, each listing its topics / lectures. */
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
    val chapters = groupByLabel(topics, NO_CHAPTER) { it.chapter }

    Panel(Modifier.padding(horizontal = Space.l), contentPadding = 0.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(Space.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(subject, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(Fmt.plural(chapters.size, "chapter"), Fmt.plural(topics.size, "topic")).joinToString(" · "),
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
                contentDescription = if (expanded) "Collapse $subject" else "Show chapters in $subject",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(Modifier.padding(bottom = Space.s)) {
                chapters.forEach { chapter ->
                    Hairline()
                    Row(
                        Modifier.padding(start = Space.l, end = Space.l, top = Space.m, bottom = Space.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            chapter.name.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            Fmt.plural(chapter.items.size, "topic"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    chapter.items.sortedWith { a, b -> NaturalOrder.compare(a.name, b.name) }.forEach { t ->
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
        Text(t.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(Space.s))
        Text(
            if (t.archived) "Archived" else Fmt.relative(t.nextDue, today),
            style = MaterialTheme.typography.labelMedium,
            color = if (t.nextDue <= today && !t.archived) dot else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
