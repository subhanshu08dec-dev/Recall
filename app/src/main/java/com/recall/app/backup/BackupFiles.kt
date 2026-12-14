package com.recall.app.backup

import android.content.Context
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Automatic backups kept inside the app's private storage (included in Android's own
 * device/cloud backup). They protect against mistakes inside the app; they do NOT survive
 * an uninstall, which is why manual export to your own storage is also offered.
 */
object BackupFiles {
    private const val KEEP_DAILY = 7
    private const val KEEP_SAFETY = 5

    private fun dir(context: Context, name: String): File =
        File(context.filesDir, name).apply { mkdirs() }

    fun writeDaily(context: Context, json: String, day: LocalDate) {
        val d = dir(context, "backups")
        writeAtomically(File(d, "recall-auto-$day.json"), json)
        prune(d, "recall-auto-", KEEP_DAILY)
    }

    /** Written automatically before any "replace" restore. */
    fun writeSafetyBackup(context: Context, json: String) {
        val d = dir(context, "backups")
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss"))
        writeAtomically(File(d, "recall-before-restore-$stamp.json"), json)
        prune(d, "recall-before-restore-", KEEP_SAFETY)
    }

    /** Newest first. */
    fun list(context: Context): List<File> =
        dir(context, "backups").listFiles { f -> f.isFile && f.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()

    private fun writeAtomically(target: File, text: String) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeText(text, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.delete()
            tmp.renameTo(target)
        }
    }

    private fun prune(d: File, prefix: String, keep: Int) {
        d.listFiles { f -> f.name.startsWith(prefix) && f.name.endsWith(".json") }
            ?.sortedByDescending { it.name }
            ?.drop(keep)
            ?.forEach { it.delete() }
    }
}
