@file:OptIn(ExperimentalMaterial3Api::class)

package com.recall.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.recall.app.domain.RevisionEngine
import com.recall.app.ui.Fmt
import com.recall.app.ui.NO_CHAPTER
import com.recall.app.ui.NO_SUBJECT
import com.recall.app.ui.RecallViewModel
import com.recall.app.ui.groupByLabel
import com.recall.app.ui.normKey
import com.recall.app.ui.components.DayPickerDialog
import com.recall.app.ui.theme.Space
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/**
 * Add or edit a topic: Subject → Chapter → Topic / lecture. Subject and chapter default to the
 * last ones used, the date defaults to today, and "Save & add another" keeps the subject and
 * chapter so several lectures can be entered in a row.
 */
@Composable
fun EditTopicScreen(vm: RecallViewModel, topicId: Long?, onDone: () -> Unit) {
    val today by vm.today.collectAsStateWithLifecycle()
    val all by vm.allTopics.collectAsStateWithLifecycle()
    val isEdit = topicId != null

    var loaded by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var exam by rememberSaveable { mutableStateOf("") }
    var subject by rememberSaveable { mutableStateOf("") }
    var chapter by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var completedOn by rememberSaveable { mutableStateOf(today) }
    var hasRevisions by rememberSaveable { mutableStateOf(false) }
    var showDate by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf(false) }
    var subjectError by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val subjectFocus = remember { FocusRequester() }

    LaunchedEffect(topicId) {
        if (loaded) return@LaunchedEffect
        if (topicId != null) {
            val t = vm.topic(topicId).first()
            if (t != null) {
                name = t.name; exam = t.exam; subject = t.subject; chapter = t.chapter
                notes = t.notes; completedOn = t.completedOn; hasRevisions = t.totalRevisions > 0
            }
        } else {
            // Start from the last subject and chapter used, so a run of lectures is quick to enter.
            val last = vm.allTopics.first { it != null }?.maxByOrNull { it.createdAt }
            if (last != null) {
                subject = last.subject
                chapter = last.chapter
            }
            delay(150) // let the text field attach before focusing it
            runCatching { if (subject.isBlank()) subjectFocus.requestFocus() else focus.requestFocus() }
        }
        loaded = true
    }

    val topics = all.orEmpty()
    val subjectGroups = groupByLabel(topics.filter { it.subject.isNotBlank() }, NO_SUBJECT) { it.subject }
    val subjectSuggestions = subjectGroups.map { it.name }
        .filter { subject.isBlank() || (it.contains(subject.trim(), true) && !it.equals(subject.trim(), true)) }.take(8)
    val chapterSuggestions = groupByLabel(
        topics.filter { normKey(it.subject) == normKey(subject) && it.chapter.isNotBlank() }, NO_CHAPTER,
    ) { it.chapter }.map { it.name }
        .filter { chapter.isBlank() || (it.contains(chapter.trim(), true) && !it.equals(chapter.trim(), true)) }.take(8)

    // Re-use the spelling already in the library, so "history" lands in "History".
    fun canonicalSubject(): String {
        val typed = subject.trim().replace(Regex("\\s+"), " ")
        return subjectGroups.firstOrNull { it.key == normKey(typed) }?.name ?: typed
    }
    fun canonicalChapter(subj: String): String {
        val typed = chapter.trim().replace(Regex("\\s+"), " ")
        val existing = topics.filter { normKey(it.subject) == normKey(subj) && it.chapter.isNotBlank() }
        return groupByLabel(existing, NO_CHAPTER) { it.chapter }.firstOrNull { it.key == normKey(typed) }?.name ?: typed
    }

    fun save(addAnother: Boolean) {
        subjectError = subject.isBlank()
        nameError = name.isBlank()
        if (subjectError || nameError) return
        val subj = canonicalSubject()
        val chap = canonicalChapter(subj)
        val title = name.trim()
        if (topicId != null) {
            vm.updateTopic(topicId, title, exam, subj, chap, notes, completedOn)
            onDone()
        } else {
            vm.addTopic(title, exam, subj, chap, notes, completedOn)
            if (addAnother) {
                // Keep subject and chapter: the next lecture goes in the same place.
                subject = subj; chapter = chap
                name = ""; notes = ""; nameError = false
                runCatching { focus.requestFocus() }
            } else {
                onDone()
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(if (isEdit) "Edit topic" else "New topic", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.Outlined.Close, contentDescription = "Close") } },
                actions = { TextButton(onClick = { save(false) }) { Text("Save") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.9f)),
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Space.gutter, vertical = Space.s),
            verticalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            Field(
                value = subject, onChange = { subject = it; subjectError = false }, label = "Subject",
                placeholder = "e.g. History, Mathematics",
                modifier = Modifier.focusRequester(subjectFocus),
                isError = subjectError, supporting = if (subjectError) "Choose or type a subject" else null,
            )
            Suggestions(subjectSuggestions) { subject = it; subjectError = false }
            Field(value = chapter, onChange = { chapter = it }, label = "Chapter (optional)", placeholder = "e.g. Indus Valley Civilization")
            Suggestions(chapterSuggestions) { chapter = it }
            Field(
                value = name, onChange = { name = it; nameError = false }, label = "Topic / lecture",
                placeholder = "e.g. Lecture 2, or Profit and Loss",
                modifier = Modifier.focusRequester(focus),
                isError = nameError, supporting = if (nameError) "A topic name is required" else "Put the lecture number in the name, e.g. “Lecture 3”.",
            )

            DateField(
                label = "Completed on",
                value = if (completedOn == today) "Today · ${Fmt.date(completedOn, today)}" else Fmt.fullDate(completedOn),
                onClick = { showDate = true },
            )
            val firstDue = RevisionEngine.initial(completedOn, today).nextDue
            Text(
                when {
                    isEdit && hasRevisions -> "Revisions are already recorded, so changing this date won't move the schedule."
                    completedOn < today - 1 -> "Completed earlier — Revision 1 will be due today, then the schedule continues from there."
                    else -> "Revision 1 will be due ${Fmt.phrase(firstDue, today)}."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Field(
                value = notes, onChange = { notes = it }, label = "Notes (optional)",
                placeholder = "Formulas, sources, weak spots…", singleLine = false,
            )

            Spacer(Modifier.height(Space.s))
            Button(
                onClick = { save(false) },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = MaterialTheme.shapes.medium,
            ) { Text(if (isEdit) "Save changes" else "Save topic") }
            if (!isEdit) {
                OutlinedButton(
                    onClick = { save(true) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = MaterialTheme.shapes.medium,
                ) { Text("Save & add another") }
            }
            Spacer(Modifier.height(Space.xl))
        }
    }

    if (showDate) {
        DayPickerDialog(
            initial = completedOn,
            today = today,
            allowPast = true,
            allowFuture = false,
            onDismiss = { showDate = false },
            onPick = { completedOn = it; showDate = false },
        )
    }
}

@Composable
private fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    isError: Boolean = false,
    supporting: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        isError = isError,
        supportingText = if (supporting != null) {
            { Text(supporting) }
        } else {
            null
        },
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = if (singleLine) ImeAction.Next else ImeAction.Default,
        ),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
    )
}

@Composable
private fun Suggestions(items: List<String>, onPick: (String) -> Unit) {
    if (items.isEmpty()) return
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        items.forEach { s ->
            SuggestionChip(onClick = { onPick(s) }, label = { Text(s, maxLines = 1) })
        }
    }
}

/** Read-only text field that opens the date picker when tapped. */
@Composable
private fun DateField(label: String, value: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    LaunchedEffect(interaction) {
        interaction.interactions.collect { if (it is PressInteraction.Release) onClick() }
    }
    OutlinedTextField(
        value = value,
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        trailingIcon = { Icon(Icons.Outlined.Event, contentDescription = "Choose date") },
        modifier = Modifier.fillMaxWidth(),
        interactionSource = interaction,
        shape = MaterialTheme.shapes.medium,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
    )
}
