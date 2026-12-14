package com.recall.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.recall.app.domain.ScheduleState

/**
 * A topic the user has learned. Dates are local calendar dates stored as epoch days.
 * A topic is never removed automatically; only an explicit delete removes it.
 */
@Entity(
    tableName = "topics",
    indices = [Index("nextDue"), Index("exam"), Index("subject"), Index("archived")],
)
data class TopicEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val exam: String,
    val subject: String,
    val chapter: String,
    val notes: String,
    /** Day 0. */
    val completedOn: Long,
    /** Wall-clock millis when the topic was added. */
    val createdAt: Long,
    val stage: Int,
    val nextDue: Long,
    val maintenanceInterval: Int,
    val lastRevisedOn: Long?,
    val totalRevisions: Int,
    /** Number of times recall was rated "Forgot". */
    val lapses: Int,
    val archived: Boolean,
)

val TopicEntity.schedule: ScheduleState get() = ScheduleState(stage, nextDue, maintenanceInterval)

/** "Indus Valley Civilization · History" (chapter · subject) with empty parts omitted. */
val TopicEntity.contextLine: String get() = listOf(chapter, subject).map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" · ")

/** Number shown in "Revision N is due". */
val TopicEntity.nextRevisionNumber: Int get() = totalRevisions + 1

object LogKind {
    const val REVISION = 0
    const val SNOOZE = 1
    const val RESCHEDULE = 2
    const val CREATED = 3
}

/** Append-only history. Entries are only removed when their topic is explicitly deleted. */
@Entity(
    tableName = "revision_log",
    foreignKeys = [
        ForeignKey(
            entity = TopicEntity::class,
            parentColumns = ["id"],
            childColumns = ["topicId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("topicId"), Index("doneOn")],
)
data class RevisionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val topicId: Long,
    val kind: Int,
    /** Day the action happened (epoch day). */
    val doneOn: Long,
    /** Day the revision had been due (epoch day). */
    val dueOn: Long,
    /** [com.recall.app.domain.Recall.code] for revisions, null otherwise. */
    val recall: Int?,
    val stageBefore: Int,
    val stageAfter: Int,
    val nextDueAfter: Long,
    val createdAt: Long,
)
