@file:OptIn(ExperimentalMaterial3Api::class)

package com.recall.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.recall.app.ui.Fmt
import com.recall.app.ui.RecallViewModel
import com.recall.app.ui.components.EmptyState
import com.recall.app.ui.components.Hairline
import com.recall.app.ui.components.TopicRow
import com.recall.app.ui.theme.Space

@Composable
fun TopicsScreen(vm: RecallViewModel, contentPadding: PaddingValues, onOpenTopic: (Long) -> Unit) {
    val all by vm.allTopics.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var exam by rememberSaveable { mutableStateOf<String?>(null) }
    var subject by rememberSaveable { mutableStateOf<String?>(null) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    val topics = all ?: return

    val pool = topics.filter { it.archived == showArchived }
    val exams = pool.map { it.exam }.filter { it.isNotBlank() }.distinct().sortedBy { it.lowercase() }
    val subjects = pool.filter { exam == null || it.exam == exam }
        .map { it.subject }.filter { it.isNotBlank() }.distinct().sortedBy { it.lowercase() }
    val q = query.trim()
    val shown = pool.filter { t ->
        (exam == null || t.exam == exam) &&
            (subject == null || t.subject == subject) &&
            (q.isEmpty() || listOf(t.name, t.exam, t.subject, t.chapter, t.notes).any { it.contains(q, ignoreCase = true) })
    }.sortedWith(compareBy({ it.exam.lowercase() }, { it.subject.lowercase() }, { it.chapter.lowercase() }, { it.name.lowercase() }))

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
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ),
                )
            }
        }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = Space.gutter, vertical = Space.s),
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                item {
                    FilterChip(
                        selected = showArchived,
                        onClick = { showArchived = !showArchived; exam = null; subject = null },
                        label = { Text("Archived") },
                    )
                }
                items(exams) { e ->
                    FilterChip(
                        selected = exam == e,
                        onClick = { exam = if (exam == e) null else e; subject = null },
                        label = { Text(e) },
                    )
                }
            }
        }
        if (subjects.size > 1) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Space.gutter),
                    horizontalArrangement = Arrangement.spacedBy(Space.s),
                ) {
                    items(subjects) { s ->
                        FilterChip(
                            selected = subject == s,
                            onClick = { subject = if (subject == s) null else s },
                            label = { Text(s) },
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(Space.s)) }

        if (shown.isEmpty()) {
            item {
                EmptyState(
                    title = when {
                        topics.isEmpty() -> "No topics yet"
                        showArchived -> "Nothing archived"
                        else -> "No matches"
                    },
                    body = when {
                        topics.isEmpty() -> "Tap “Add topic” after you finish studying something."
                        showArchived -> "Archived topics keep their full history but stop sending reminders."
                        else -> "Try a different search or clear the filters."
                    },
                )
            }
        } else {
            items(shown, key = { it.id }) { t ->
                TopicRow(t, today, onOpen = { onOpenTopic(t.id) })
                Hairline()
            }
        }
    }
}
