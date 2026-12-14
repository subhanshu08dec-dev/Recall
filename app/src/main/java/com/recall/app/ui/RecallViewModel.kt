package com.recall.app.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.Settings as AndroidSettings
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.recall.app.BuildConfig
import com.recall.app.RecallApp
import com.recall.app.backup.BackupCodec
import com.recall.app.backup.BackupData
import com.recall.app.data.RevisionLogEntity
import com.recall.app.data.Settings
import com.recall.app.data.TopicEntity
import com.recall.app.domain.Recall
import com.recall.app.notify.Notifier
import com.recall.app.notify.ReminderScheduler
import com.recall.app.update.UpdateChecker
import com.recall.app.update.UpdateInfo
import com.recall.app.update.UpdateInstaller
import com.recall.app.update.UpdateResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

/** Activity-scoped ViewModel shared by all screens. Writes run in the app scope so they finish even if the screen closes. */
class RecallViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as RecallApp
    private val repo = app.repository
    private val settingsStore = app.settings

    private val _today = MutableStateFlow(LocalDate.now().toEpochDay())
    val today: StateFlow<Long> = _today.asStateFlow()

    /** null until the database has answered, so screens don't flash an empty state. */
    val activeTopics: StateFlow<List<TopicEntity>?> =
        repo.topicDao.observeActive().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val allTopics: StateFlow<List<TopicEntity>?> =
        repo.topicDao.observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val revisions: StateFlow<List<RevisionLogEntity>> =
        repo.logDao.observeRevisions().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val settings: StateFlow<Settings> =
        settingsStore.flow.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages

    /** Called on every resume: picks up a new calendar day and re-arms reminders. */
    fun onResume() {
        _today.value = LocalDate.now().toEpochDay()
        app.appScope.launch { ReminderScheduler.rearm(app) }
        if (!autoChecked) {
            autoChecked = true
            checkForUpdates(manual = false)
        }
    }

    // ---------- Updates ----------

    private var autoChecked = false
    private val _update = MutableStateFlow<UpdateInfo?>(null)
    /** Non-null when a newer version has been found. */
    val update: StateFlow<UpdateInfo?> = _update.asStateFlow()
    private val _checking = MutableStateFlow(false)
    val checking: StateFlow<Boolean> = _checking.asStateFlow()

    fun checkForUpdates(manual: Boolean) {
        if (_checking.value) return
        _checking.value = true
        viewModelScope.launch {
            val r = UpdateChecker.check(BuildConfig.VERSION_CODE)
            _checking.value = false
            when (r) {
                is UpdateResult.Available -> {
                    _update.value = r.info
                    if (manual) say("RECALL ${r.info.versionName} is available")
                }
                is UpdateResult.UpToDate -> if (manual) say("You have the latest version (${BuildConfig.VERSION_NAME})")
                UpdateResult.NotVisible -> if (manual) {
                    say("Opening the releases page — the app can't see releases while the GitHub repository is private")
                    openUrl(UpdateChecker.RELEASES_PAGE)
                }
                is UpdateResult.Failed -> if (manual) say("Couldn't check: ${r.reason}")
            }
        }
    }

    /** Download progress 0–100 while an update is downloading, otherwise null. */
    private val _download = MutableStateFlow<Int?>(null)
    val download: StateFlow<Int?> = _download.asStateFlow()

    /**
     * Downloads the new APK inside the app and opens Android's installer, which replaces
     * the old version in place (same signing key), keeping all data. Android always shows
     * its own "Update" confirmation; apps outside the Play Store can't skip it.
     */
    fun openUpdate(info: UpdateInfo) {
        val url = info.apkUrl
        if (url == null) {
            openUrl(info.pageUrl)
            return
        }
        if (!app.packageManager.canRequestPackageInstalls()) {
            say("Allow RECALL to install updates, then come back and tap Update again")
            openIntent(Intent(AndroidSettings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}")))
            return
        }
        if (_download.value != null) return
        _download.value = 0
        app.appScope.launch {
            try {
                val file = UpdateInstaller.download(app, url) { pct -> _download.value = pct }
                withContext(Dispatchers.Main) { UpdateInstaller.install(app, file) }
            } catch (e: Exception) {
                say("Download failed: ${e.message ?: "check your internet"}")
            } finally {
                _download.value = null
            }
        }
    }

    private fun openIntent(intent: Intent) {
        try {
            app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            say("Couldn't open system settings")
        }
    }

    private fun openUrl(url: String) {
        try {
            app.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            say("No browser found to open $url")
        }
    }

    fun topic(id: Long): Flow<TopicEntity?> = repo.topicDao.observe(id)
    fun history(id: Long): Flow<List<RevisionLogEntity>> = repo.logDao.observeFor(id)

    private fun say(msg: String) {
        _messages.tryEmit(msg)
    }

    private fun write(block: suspend () -> Unit) {
        app.appScope.launch {
            try {
                block()
            } catch (e: Exception) {
                say("Something went wrong: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    // ---------- Topics ----------

    fun addTopic(name: String, exam: String, subject: String, chapter: String, notes: String, completedOn: Long) = write {
        val id = repo.addTopic(name, exam, subject, chapter, notes, completedOn)
        val t = repo.topicDao.get(id)
        say("Saved. First revision ${t?.let { Fmt.phrase(it.nextDue, repo.today()) } ?: "scheduled"}.")
    }

    fun updateTopic(id: Long, name: String, exam: String, subject: String, chapter: String, notes: String, completedOn: Long) = write {
        repo.updateTopic(id, name, exam, subject, chapter, notes, completedOn)
        say("Changes saved")
    }

    private val recentlyRevised = HashMap<Long, Long>()

    /** One tap must count once: a repeated tap on the same topic within ~1s is ignored. */
    private fun claim(id: Long): Boolean {
        val now = System.currentTimeMillis()
        val last = recentlyRevised[id]
        if (last != null && now - last < 1200) return false
        recentlyRevised[id] = now
        return true
    }

    fun markRevised(id: Long, recall: Recall) {
        if (claim(id)) recordRevision(id, recall)
    }

    /** Marks several topics (a whole chapter card) as revised with a single message. */
    fun markAllRevised(ids: List<Long>) {
        val fresh = ids.filter { claim(it) }
        if (fresh.isEmpty()) return
        write {
            fresh.forEach { repo.markRevised(it, Recall.EASY) }
            say(if (fresh.size == 1) "1 topic revised" else "${fresh.size} topics revised")
        }
    }

    private fun recordRevision(id: Long, recall: Recall) = write {
        repo.markRevised(id, recall)
        val t = repo.topicDao.get(id)
        if (t != null) say("Next revision ${Fmt.phrase(t.nextDue, repo.today())}")
    }

    fun snooze(id: Long, days: Int) = write {
        repo.snooze(id, days)
        say(if (days == 1) "Snoozed until tomorrow" else "Snoozed for $days days")
    }

    fun reschedule(id: Long, date: Long) = write {
        repo.reschedule(id, date)
        say("Moved to ${Fmt.date(date)}")
    }

    fun setArchived(id: Long, archived: Boolean) = write {
        repo.setArchived(id, archived)
        say(if (archived) "Archived. History kept; reminders paused." else "Restored to your revision schedule")
    }

    fun delete(id: Long) = write {
        repo.delete(id)
        say("Topic deleted")
    }

    // ---------- Settings ----------

    fun setReminderTime(hour: Int, minute: Int) = write {
        settingsStore.setReminderTime(hour, minute)
        ReminderScheduler.schedule(app, hour, minute)
        say("Daily reminder set for ${Fmt.time(hour, minute)}")
    }

    fun setIndividual(value: Boolean) = write { settingsStore.setIndividualReminders(value) }
    fun setTheme(mode: Int) = write { settingsStore.setThemeMode(mode) }
    fun setAutoBackup(value: Boolean) = write { settingsStore.setAutoBackup(value) }

    fun sendTestNotification() = write {
        if (!Notifier.canPost(app)) {
            say("Notifications are turned off for RECALL")
        } else {
            Notifier.postDaily(app, force = true)
        }
    }

    // ---------- Backup ----------

    fun exportJson(uri: Uri) = write {
        val json = repo.exportJson()
        writeUri(uri, json)
        say("Backup saved (${repo.topicDao.all().size} topics)")
    }

    fun exportCsv(uri: Uri) = write {
        writeUri(uri, repo.exportCsv())
        say("CSV exported")
    }

    /** Writes a full backup to a temporary file and opens Android's share sheet (WhatsApp, Drive, Nearby Share…). */
    fun shareBackup() = write {
        val json = repo.exportJson()
        val dir = File(app.cacheDir, "exports").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "recall-data-${LocalDate.now()}.json")
        file.writeText(json, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "RECALL data backup")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "Send RECALL data").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        withContext(Dispatchers.Main) { app.startActivity(chooser) }
    }

    /** Reads and validates a backup without changing anything. */
    suspend fun readBackup(uri: Uri): Result<BackupData> = withContext(Dispatchers.IO) {
        runCatching {
            val text = app.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                ?: throw IllegalArgumentException("Could not open the file.")
            BackupCodec.decode(text)
        }
    }

    suspend fun readBackup(file: File): Result<BackupData> = withContext(Dispatchers.IO) {
        runCatching { BackupCodec.decode(file.readText(Charsets.UTF_8)) }
    }

    fun restore(data: BackupData, replace: Boolean) = write {
        val r = repo.import(data, replace)
        say(
            if (r.replaced) "Restored ${Fmt.plural(r.added, "topic")}. Your previous data was saved first."
            else "Added ${Fmt.plural(r.added, "topic")}; ${r.skipped} already present",
        )
    }

    private suspend fun writeUri(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        val out = app.contentResolver.openOutputStream(uri, "wt") ?: throw IllegalStateException("Could not open the file")
        out.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }
}
