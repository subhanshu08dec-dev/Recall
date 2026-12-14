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
import com.recall.app.ui.RecallViewModel
import com.recall.app.ui.components.DayPickerDialog
import com.recall.app.ui.theme.Space
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/**
 * Add or edit a topic. Optimised for speed: name is focused immediately, exam and subject
 * default to the last ones used, the date defaults to today, and "Save & add another"
 * keeps the context for entering several topics in a row.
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
    val focus = remember { FocusRequester() }

    LaunchedEffect(topicId) {
        if (loaded) return@LaunchedEffect
        if (topicId != null) {
            val t = vm.topic(topicId).first()
            if (t != null) {
                name = t.name; exam = t.exam; subject = t.subject; chapter = t.chapter
                notes = t.notes; completedOn = t.completedOn; hasRevisions = t.totalRevisions > 0
            }
        } else {
            val last = vm.allTopics.first { it != null }?.maxByOrNull { it.createdAt }
            if (last != null) {
                exam = last.exam
                subject = last.subject
            }
            delay(150) // let the text field attach before focusing it
            runCatching { focus.requestFocus() }
        }
        loaded = true
    }

    val topics = all.orEmpty()
    val examSuggestions = topics.map { it.exam }.filter { it.isNotBlank() }.distinct()
        .filter { exam.isBlank() || (it.contains(exam, true) && !it.equals(exam, true)) }.take(6)
    val subjectSuggestions = topics.filter { exam.isBlank() || it.exam.equals(exam, true) }
        .map { it.subject }.filter { it.isNotBlank() }.distinct()
        .filter { subject.isBlank() || (it.contains(subject, true) && !it.equals(subject, true)) }.take(6)

    fun save(addAnother: Boolean) {
        if (name.isBlank()) {
            nameError = true
            return
        }
        if (topicId != null) {
            vm.updateTopic(topicId, name, exam, subject, chapter, notes, completedOn)
            onDone()
        } else {
            vm.addTopic(name, exam, subject, chapter, notes, completedOn)
            if (addAnother) {
                name = ""; chapter = ""; notes = ""; nameError = false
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
                value = name, onChange = { name = it; nameError = false }, label = "Topic",
                placeholder = "e.g. Basic Percentage Concepts",
                modifier = Modifier.focusRequester(focus),
                isError = nameError, supporting = if (nameError) "A topic name is required" else null,
            )
            Field(value = exam, onChange = { exam = it }, label = "Exam / course", placeholder = "e.g. SSC CGL, IGNOU B.Sc.")
            Suggestions(examSuggestions) { exam = it }
            Field(value = subject, onChange = { subject = it }, label = "Subject", placeholder = "e.g. Mathematics")
            Suggestions(subjectSuggestions) { subject = it }
            Field(value = chapter, onChange = { chapter = it }, label = "Chapter (optional)", placeholder = "e.g. Percentage")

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
