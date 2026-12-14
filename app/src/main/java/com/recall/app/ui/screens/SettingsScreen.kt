@file:OptIn(ExperimentalMaterial3Api::class)

package com.recall.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.recall.app.BuildConfig
import com.recall.app.backup.BackupData
import com.recall.app.backup.BackupFiles
import com.recall.app.data.ThemeMode
import com.recall.app.notify.ReminderScheduler
import com.recall.app.ui.Fmt
import com.recall.app.ui.RecallViewModel
import com.recall.app.ui.SystemSettings
import com.recall.app.ui.components.Hairline
import com.recall.app.ui.components.Panel
import com.recall.app.ui.components.SectionHeader
import com.recall.app.ui.components.TimePickerDialog
import com.recall.app.ui.theme.LocalStatusColors
import com.recall.app.ui.theme.Space
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun SettingsScreen(vm: RecallViewModel, contentPadding: PaddingValues) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val updateInfo by vm.update.collectAsStateWithLifecycle()
    val checking by vm.checking.collectAsStateWithLifecycle()
    val download by vm.download.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val status = LocalStatusColors.current

    // Re-read OS state every time the user comes back from system settings.
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val notifOk = remember(tick) { SystemSettings.notificationsEnabled(context) }
    val exactOk = remember(tick) { ReminderScheduler.canScheduleExact(context) }
    val batteryOk = remember(tick) { SystemSettings.ignoringBatteryOptimizations(context) }

    var showTime by remember { mutableStateOf(false) }
    var showHowItWorks by remember { mutableStateOf(false) }
    var showAutoBackups by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<BackupData?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val stamp = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportJson(uri)
    }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) vm.exportCsv(uri)
    }
    val importJson = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            vm.readBackup(uri).onSuccess { pendingRestore = it }.onFailure { error = it.message }
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + Space.xl),
    ) {
        item {
            Text(
                "Settings",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(start = Space.gutter, end = Space.gutter, top = Space.xl),
            )
        }

        item { SectionHeader("Reminders") }
        item {
            SettingRow(
                title = "Daily reminder",
                subtitle = Fmt.time(settings.reminderHour, settings.reminderMinute),
                onClick = { showTime = true },
            )
            Hairline()
            Column(Modifier.padding(horizontal = Space.gutter, vertical = Space.m)) {
                Text("Notification style", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(Space.s))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !settings.individualReminders,
                        onClick = { vm.setIndividual(false) },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    ) { Text("Summary") }
                    SegmentedButton(
                        selected = settings.individualReminders,
                        onClick = { vm.setIndividual(true) },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    ) { Text("Summary + topics") }
                }
                Spacer(Modifier.height(Space.xs))
                Text(
                    "Each-topic mode adds up to five quiet notifications, each with a Snooze action. Never more, to avoid spam.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Hairline()
            SettingRow(
                title = "Send a test reminder",
                subtitle = "Shows today's reminder now",
                onClick = { vm.sendTestNotification() },
            )
        }

        item { SectionHeader("Reliability") }
        item {
            StatusRow(
                title = "Notifications",
                ok = notifOk,
                okText = "Allowed",
                fixText = "Blocked — tap to allow",
                okColor = status.done,
                badColor = status.overdue,
                onClick = {
                    if (Build.VERSION.SDK_INT >= 33 && !SystemSettings.notificationPermissionGranted(context)) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        SystemSettings.openNotificationSettings(context)
                    }
                },
            )
            Hairline()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                StatusRow(
                    title = "Exact-time alarms",
                    ok = exactOk,
                    okText = "Allowed — reminders arrive on time",
                    fixText = "Off — reminders may be a little late. Tap to allow",
                    okColor = status.done,
                    badColor = status.partial,
                    onClick = { SystemSettings.openExactAlarmSettings(context) },
                )
                Hairline()
            }
            StatusRow(
                title = "Battery optimisation",
                ok = batteryOk,
                okText = "Unrestricted",
                fixText = "Optimised — tap, find RECALL, choose “Don't optimise”",
                okColor = status.done,
                badColor = status.partial,
                onClick = { SystemSettings.openBatterySettings(context) },
            )
            Text(
                "Some phones (Xiaomi/Redmi, Realme, Oppo, Vivo, Samsung) also stop apps in the background. If reminders don't arrive, enable “Autostart” for RECALL and lock it in recent apps. RECALL also re-checks every few hours and after every restart, so a missed reminder is delivered later rather than lost.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Space.gutter, vertical = Space.m),
            )
        }

        item { SectionHeader("Appearance") }
        item {
            Column(Modifier.padding(horizontal = Space.gutter, vertical = Space.m)) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    val modes = listOf(ThemeMode.SYSTEM to "System", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark")
                    modes.forEachIndexed { i, (mode, label) ->
                        SegmentedButton(
                            selected = settings.themeMode == mode,
                            onClick = { vm.setTheme(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index = i, count = modes.size),
                        ) { Text(label) }
                    }
                }
            }
        }

        item { SectionHeader("Move to another phone") }
        item {
            Panel(Modifier.padding(horizontal = Space.l)) {
                Text("Export data", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Saves every topic and the complete revision history in one file.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Space.m))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    Button(onClick = { exportJson.launch("recall-data-$stamp.json") }, modifier = Modifier.weight(1f)) { Text("Save file") }
                    OutlinedButton(onClick = { vm.shareBackup() }, modifier = Modifier.weight(1f)) { Text("Share…") }
                }
                Spacer(Modifier.height(Space.l))
                Hairline(Modifier.padding(end = 0.dp))
                Spacer(Modifier.height(Space.l))
                Text("Import data", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Choose a RECALL data file. You'll see what's inside before anything changes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Space.m))
                Button(
                    onClick = { importJson.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Import data file") }
                Spacer(Modifier.height(Space.l))
                Text(
                    "To switch phones:\n1. Here, tap Share… and send the file to yourself (Drive, WhatsApp, Telegram, Nearby Share) — or Save file.\n2. Install RECALL on the new phone.\n3. Open Settings → Import data file and pick that file.\nAll topics, dates and history move across; reminders continue on the new phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item { SectionHeader("Backup & restore") }
        item {
            SettingRow(
                title = "Export full backup",
                subtitle = "All topics and complete revision history (.json)",
                onClick = { exportJson.launch("recall-backup-$stamp.json") },
            )
            Hairline()
            SettingRow(
                title = "Export topics as spreadsheet",
                subtitle = "For Excel or Google Sheets (.csv). Not restorable.",
                onClick = { exportCsv.launch("recall-topics-$stamp.csv") },
            )
            Hairline()
            SettingRow(
                title = "Restore from backup file",
                subtitle = "You'll see what's inside and choose before anything changes",
                onClick = { importJson.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
            )
            Hairline()
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { vm.setAutoBackup(!settings.autoBackup) }
                    .padding(horizontal = Space.gutter, vertical = Space.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Automatic daily backup", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (settings.lastAutoBackupDay >= 0) "Last: ${Fmt.date(settings.lastAutoBackupDay)} · last 7 kept on this phone"
                        else "Keeps the last 7 days on this phone",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = settings.autoBackup, onCheckedChange = { vm.setAutoBackup(it) })
            }
            Hairline()
            SettingRow(
                title = "Restore an automatic backup",
                subtitle = "Daily snapshots and safety copies made before restores",
                onClick = { showAutoBackups = true },
            )
            Text(
                "Automatic backups live inside the app and are removed if you uninstall it. Export a full backup to Google Drive or your Downloads folder every few weeks.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Space.gutter, vertical = Space.m),
            )
        }

        item { SectionHeader("About") }
        item {
            SettingRow(
                title = when {
                    download != null -> "Downloading update… $download%"
                    checking -> "Checking for updates…"
                    updateInfo != null -> "Update to ${updateInfo?.versionName}"
                    else -> "Check for updates"
                },
                subtitle = if (updateInfo != null) "Downloads and opens the installer. Your data is kept."
                else "Installed: ${BuildConfig.VERSION_NAME}",
                onClick = {
                    val u = updateInfo
                    if (u != null) vm.openUpdate(u) else vm.checkForUpdates(manual = true)
                },
            )
            Hairline()
            SettingRow(title = "How the schedule works", subtitle = "Day 1, 3, 5, 8 … 360, then every 30–60 days for life", onClick = { showHowItWorks = true })
            Hairline()
            SettingRow(title = "RECALL ${BuildConfig.VERSION_NAME}", subtitle = "Never let learning fade. Works fully offline.", onClick = null)
        }
    }

    if (showTime) {
        TimePickerDialog(
            hour = settings.reminderHour,
            minute = settings.reminderMinute,
            onDismiss = { showTime = false },
            onPick = { h, m ->
                vm.setReminderTime(h, m)
                showTime = false
            },
        )
    }

    pendingRestore?.let { data ->
        val revisionsCount = data.logs.count { it.kind == 0 }
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("Restore this backup?") },
            text = {
                Text(
                    "It contains ${Fmt.plural(data.topics.size, "topic")} and ${Fmt.plural(revisionsCount, "revision")}" +
                        (if (data.exportedAt > 0) ", saved ${Fmt.fullDate(java.time.Instant.ofEpochMilli(data.exportedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay())}" else "") +
                        ".\n\nAdd missing — keeps everything you have and adds topics that aren't already here.\n\nReplace all — makes the app exactly match the backup. Your current data is saved as a safety copy first.",
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.restore(data, replace = false); pendingRestore = null }) { Text("Add missing") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { pendingRestore = null }) { Text("Cancel") }
                    TextButton(onClick = { vm.restore(data, replace = true); pendingRestore = null }) {
                        Text("Replace all", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
        )
    }

    if (showAutoBackups) {
        val files = remember { BackupFiles.list(context) }
        AlertDialog(
            onDismissRequest = { showAutoBackups = false },
            title = { Text("Automatic backups") },
            text = {
                if (files.isEmpty()) {
                    Text("No automatic backups yet. The first one is made within a few hours of installing.")
                } else {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        files.forEach { f ->
                            Text(
                                describe(f),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showAutoBackups = false
                                        scope.launch {
                                            vm.readBackup(f).onSuccess { pendingRestore = it }.onFailure { error = it.message }
                                        }
                                    }
                                    .padding(vertical = Space.m),
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAutoBackups = false }) { Text("Close") } },
        )
    }

    if (showHowItWorks) {
        AlertDialog(
            onDismissRequest = { showHowItWorks = false },
            title = { Text("How the schedule works") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    run {
                        Text(
                            "The day you complete a topic is Day 0. Revisions follow on Day 1, 3, 5, 8, 12, 17, 24, 32, 42, 55, 70, 90, 120, 150, 180, 210, 240, 270, 300, 330 and 360.\n\n" +
                                "After that the topic stays in lifetime maintenance, revised every 30–60 days. It is never retired automatically.\n\n" +
                                "Remembered easily — moves to the next step.\n" +
                                "Partially — comes back within 3 days and steps back one rung, then rebuilds.\n" +
                                "Forgot — comes back tomorrow and drops to a shorter sequence (about half way down the ladder). History is never deleted.\n\n" +
                                "Spacing is always measured from the day you actually revise, so a late revision doesn't cause a pile-up. Overdue topics stay on your list until you act on them.\n\n" +
                                "This schedule is a sensible starting model, not a guarantee of perfect intervals for everyone.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showHowItWorks = false }) { Text("Got it") } },
        )
    }

    error?.let { msg ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text("Couldn't read that file") },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } },
        )
    }
}

private fun describe(f: File): String {
    val n = f.name.removeSuffix(".json")
    return when {
        n.startsWith("recall-auto-") -> "Daily · " + n.removePrefix("recall-auto-")
        n.startsWith("recall-before-restore-") -> "Before restore · " + n.removePrefix("recall-before-restore-")
        else -> n
    }
}

@Composable
private fun SettingRow(title: String, subtitle: String?, onClick: (() -> Unit)?) {
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = Space.gutter, vertical = Space.m),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StatusRow(
    title: String,
    ok: Boolean,
    okText: String,
    fixText: String,
    okColor: Color,
    badColor: Color,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Space.gutter, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(if (ok) okText else fixText, style = MaterialTheme.typography.bodySmall, color = if (ok) okColor else badColor)
        }
        Spacer(Modifier.width(Space.s))
        Text(if (ok) "✓" else "Fix", style = MaterialTheme.typography.labelLarge, color = if (ok) okColor else MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp))
    }
}
