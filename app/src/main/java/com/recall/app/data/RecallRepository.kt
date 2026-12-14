package com.recall.app.data

import android.content.Context
import androidx.room.withTransaction
import com.recall.app.backup.BackupCodec
import com.recall.app.backup.BackupData
import com.recall.app.backup.BackupFiles
import com.recall.app.domain.Recall
import com.recall.app.domain.RevisionEngine
import com.recall.app.domain.ScheduleState
import com.recall.app.notify.Notifier
import java.time.LocalDate

data class ImportResult(val added: Int, val skipped: Int, val replaced: Boolean)

class RecallRepository(
    private val context: Context,
    val db: RecallDatabase,
) {
    val topicDao = db.topics()
    val logDao = db.logs()

    fun today(): Long = LocalDate.now().toEpochDay()

    suspend fun addTopic(
        name: String,
        exam: String,
        subject: String,
        chapter: String,
        notes: String,
        completedOn: Long,
    ): Long = db.withTransaction {
        val today = today()
        val day0 = minOf(completedOn, today) // a completion date cannot be in the future
        val s = RevisionEngine.initial(day0, today)
        val id = topicDao.insert(
            TopicEntity(
                name = name.trim(),
                exam = exam.trim(),
                subject = subject.trim(),
                chapter = chapter.trim(),
                notes = notes.trim(),
                completedOn = day0,
                createdAt = System.currentTimeMillis(),
                stage = s.stage,
                nextDue = s.nextDue,
                maintenanceInterval = s.maintenanceInterval,
                lastRevisedOn = null,
                totalRevisions = 0,
                lapses = 0,
                archived = false,
            ),
        )
        logDao.insert(
            RevisionLogEntity(
                topicId = id, kind = LogKind.CREATED, doneOn = day0, dueOn = day0, recall = null,
                stageBefore = 0, stageAfter = 0, nextDueAfter = s.nextDue, createdAt = System.currentTimeMillis(),
            ),
        )
        id
    }

    /**
     * Edits descriptive fields. The completion date only re-plans the schedule while no revision
     * has been recorded yet; after that, the recorded history is the source of truth.
     */
    suspend fun updateTopic(
        id: Long,
        name: String,
        exam: String,
        subject: String,
        chapter: String,
        notes: String,
        completedOn: Long,
    ) = db.withTransaction {
        val t = topicDao.get(id) ?: return@withTransaction
        val today = today()
        val day0 = minOf(completedOn, today)
        var updated = t.copy(
            name = name.trim(), exam = exam.trim(), subject = subject.trim(),
            chapter = chapter.trim(), notes = notes.trim(), completedOn = day0,
        )
        if (day0 != t.completedOn && t.totalRevisions == 0) {
            val s = RevisionEngine.initial(day0, today)
            updated = updated.copy(stage = s.stage, nextDue = s.nextDue, maintenanceInterval = s.maintenanceInterval)
        }
        topicDao.update(updated)
    }

    suspend fun markRevised(id: Long, recall: Recall) {
        db.withTransaction {
            val t = topicDao.get(id) ?: return@withTransaction
            val today = today()
            val next = RevisionEngine.review(t.schedule, recall, today)
            topicDao.update(
                t.copy(
                    stage = next.stage,
                    nextDue = next.nextDue,
                    maintenanceInterval = next.maintenanceInterval,
                    lastRevisedOn = today,
                    totalRevisions = t.totalRevisions + 1,
                    lapses = t.lapses + if (recall == Recall.FORGOT) 1 else 0,
                ),
            )
            logDao.insert(
                RevisionLogEntity(
                    topicId = id, kind = LogKind.REVISION, doneOn = today, dueOn = t.nextDue,
                    recall = recall.code, stageBefore = t.stage, stageAfter = next.stage,
                    nextDueAfter = next.nextDue, createdAt = System.currentTimeMillis(),
                ),
            )
            Unit
        }
        afterChange(id)
    }

    suspend fun snooze(id: Long, days: Int) {
        db.withTransaction {
            val t = topicDao.get(id) ?: return@withTransaction
            val next = RevisionEngine.snooze(t.schedule, days, today())
            applyMove(t, next, LogKind.SNOOZE)
        }
        afterChange(id)
    }

    suspend fun reschedule(id: Long, date: Long) {
        db.withTransaction {
            val t = topicDao.get(id) ?: return@withTransaction
            val next = RevisionEngine.reschedule(t.schedule, maxOf(date, today()))
            applyMove(t, next, LogKind.RESCHEDULE)
        }
        afterChange(id)
    }

    private suspend fun applyMove(t: TopicEntity, next: ScheduleState, kind: Int) {
        topicDao.update(t.copy(nextDue = next.nextDue))
        logDao.insert(
            RevisionLogEntity(
                topicId = t.id, kind = kind, doneOn = today(), dueOn = t.nextDue, recall = null,
                stageBefore = t.stage, stageAfter = t.stage, nextDueAfter = next.nextDue,
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    /**
     * Archiving pauses reminders but keeps all history. When a topic is restored after a long
     * pause, it is due today rather than showing as months overdue.
     */
    suspend fun setArchived(id: Long, archived: Boolean) {
        db.withTransaction {
            val t = topicDao.get(id) ?: return@withTransaction
            val nextDue = if (!archived) maxOf(t.nextDue, today()) else t.nextDue
            topicDao.update(t.copy(archived = archived, nextDue = nextDue))
        }
        afterChange(id)
    }

    suspend fun delete(id: Long) {
        db.withTransaction {
            val t = topicDao.get(id) ?: return@withTransaction
            logDao.deleteFor(id)
            topicDao.delete(t)
        }
        afterChange(id)
    }

    private suspend fun afterChange(id: Long) {
        Notifier.cancelTopic(context, id)
        if (topicDao.dueOnOrBefore(today()).isEmpty()) Notifier.cancelSummary(context)
    }

    // ---------- Backup ----------

    suspend fun exportJson(): String = BackupCodec.encode(topicDao.all(), logDao.all(), System.currentTimeMillis())

    suspend fun exportCsv(): String = BackupCodec.csv(topicDao.all())

    /**
     * Imports a backup.
     * - Merge (default): adds topics that are not already present; existing data is untouched.
     * - Replace: current data is first saved as a safety backup, then replaced.
     * Topic ids are remapped, so a backup can never overwrite an unrelated existing topic.
     */
    suspend fun import(data: BackupData, replace: Boolean): ImportResult {
        if (replace) {
            BackupFiles.writeSafetyBackup(context, exportJson())
        }
        val result = db.withTransaction {
            if (replace) {
                logDao.deleteAll()
                topicDao.deleteAll()
            }
            val existingKeys = topicDao.all().map { key(it) }.toHashSet()
            val logsByTopic = data.logs.groupBy { it.topicId }
            var added = 0
            var skipped = 0
            for (t in data.topics) {
                if (key(t) in existingKeys) {
                    skipped++
                    continue
                }
                val newId = topicDao.insert(t.copy(id = 0))
                existingKeys += key(t)
                for (l in logsByTopic[t.id].orEmpty()) {
                    logDao.insert(l.copy(id = 0, topicId = newId))
                }
                added++
            }
            ImportResult(added, skipped, replace)
        }
        Notifier.cancelSummary(context)
        return result
    }

    private fun key(t: TopicEntity): String =
        listOf(t.name, t.exam, t.subject, t.chapter).joinToString("\u0001") { it.trim().lowercase() } + "\u0001" + t.completedOn
}
