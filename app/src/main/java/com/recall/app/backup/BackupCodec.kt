package com.recall.app.backup

import com.recall.app.data.RevisionLogEntity
import com.recall.app.data.TopicEntity
import com.recall.app.domain.RevisionEngine
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

data class BackupData(
    val exportedAt: Long,
    val topics: List<TopicEntity>,
    val logs: List<RevisionLogEntity>,
)

/**
 * Versioned, human-readable JSON backup format.
 * Dates are written as ISO dates (2026-12-14) so the file is readable and portable.
 */
object BackupCodec {
    const val FORMAT = "recall-backup"
    const val VERSION = 1

    fun encode(topics: List<TopicEntity>, logs: List<RevisionLogEntity>, exportedAt: Long): String {
        val root = JSONObject()
        root.put("format", FORMAT)
        root.put("version", VERSION)
        root.put("app", "RECALL")
        root.put("exportedAt", exportedAt)
        root.put("topicCount", topics.size)
        root.put("revisionCount", logs.size)

        val ts = JSONArray()
        for (t in topics) {
            val o = JSONObject()
            o.put("id", t.id)
            o.put("name", t.name)
            o.put("exam", t.exam)
            o.put("subject", t.subject)
            o.put("chapter", t.chapter)
            o.put("notes", t.notes)
            o.put("completedOn", iso(t.completedOn))
            o.put("createdAt", t.createdAt)
            o.put("stage", t.stage)
            o.put("nextDue", iso(t.nextDue))
            o.put("maintenanceInterval", t.maintenanceInterval)
            o.put("lastRevisedOn", t.lastRevisedOn?.let { iso(it) } ?: JSONObject.NULL)
            o.put("totalRevisions", t.totalRevisions)
            o.put("lapses", t.lapses)
            o.put("archived", t.archived)
            ts.put(o)
        }
        root.put("topics", ts)

        val ls = JSONArray()
        for (l in logs) {
            val o = JSONObject()
            o.put("topicId", l.topicId)
            o.put("kind", l.kind)
            o.put("doneOn", iso(l.doneOn))
            o.put("dueOn", iso(l.dueOn))
            o.put("recall", l.recall ?: JSONObject.NULL)
            o.put("stageBefore", l.stageBefore)
            o.put("stageAfter", l.stageAfter)
            o.put("nextDueAfter", iso(l.nextDueAfter))
            o.put("createdAt", l.createdAt)
            ls.put(o)
        }
        root.put("logs", ls)
        return root.toString(2)
    }

    /** @throws IllegalArgumentException with a readable message if the file is not a valid backup. */
    fun decode(text: String): BackupData {
        val root = try {
            JSONObject(text)
        } catch (e: Exception) {
            throw IllegalArgumentException("This file is not a RECALL backup (invalid JSON).")
        }
        if (root.optString("format") != FORMAT) {
            throw IllegalArgumentException("This file is not a RECALL backup.")
        }
        val version = root.optInt("version", 0)
        if (version < 1 || version > VERSION) {
            throw IllegalArgumentException("Backup version $version is not supported by this version of RECALL.")
        }
        try {
            val topics = ArrayList<TopicEntity>()
            val ts = root.getJSONArray("topics")
            for (i in 0 until ts.length()) {
                val o = ts.getJSONObject(i)
                val name = o.getString("name").trim()
                require(name.isNotEmpty()) { "Topic #${i + 1} has no name." }
                topics += TopicEntity(
                    id = o.getLong("id"),
                    name = name,
                    exam = o.optString("exam"),
                    subject = o.optString("subject"),
                    chapter = o.optString("chapter"),
                    notes = o.optString("notes"),
                    completedOn = day(o.getString("completedOn")),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    stage = o.optInt("stage", 0).coerceIn(0, RevisionEngine.LADDER_SIZE),
                    nextDue = day(o.getString("nextDue")),
                    maintenanceInterval = o.optInt("maintenanceInterval", RevisionEngine.MAINTENANCE_MIN)
                        .coerceIn(RevisionEngine.MAINTENANCE_MIN, RevisionEngine.MAINTENANCE_MAX),
                    lastRevisedOn = if (o.isNull("lastRevisedOn")) null else day(o.getString("lastRevisedOn")),
                    totalRevisions = o.optInt("totalRevisions", 0).coerceAtLeast(0),
                    lapses = o.optInt("lapses", 0).coerceAtLeast(0),
                    archived = o.optBoolean("archived", false),
                )
            }
            val logs = ArrayList<RevisionLogEntity>()
            val ls = root.optJSONArray("logs") ?: JSONArray()
            for (i in 0 until ls.length()) {
                val o = ls.getJSONObject(i)
                logs += RevisionLogEntity(
                    topicId = o.getLong("topicId"),
                    kind = o.getInt("kind"),
                    doneOn = day(o.getString("doneOn")),
                    dueOn = day(o.getString("dueOn")),
                    recall = if (o.isNull("recall")) null else o.getInt("recall"),
                    stageBefore = o.optInt("stageBefore", 0),
                    stageAfter = o.optInt("stageAfter", 0),
                    nextDueAfter = day(o.getString("nextDueAfter")),
                    createdAt = o.optLong("createdAt", 0L),
                )
            }
            return BackupData(root.optLong("exportedAt", 0L), topics, logs)
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Exception) {
            throw IllegalArgumentException("The backup file is damaged: ${e.message}")
        }
    }

    /** Spreadsheet-friendly export of topics (UTF-8 with BOM so Excel shows Hindi/Unicode correctly). */
    fun csv(topics: List<TopicEntity>): String {
        val sb = StringBuilder("﻿")
        sb.append("Topic,Exam/Course,Subject,Chapter,Completed on,Revisions done,Last revised,Next revision,Stage,Status,Times forgotten,Notes\n")
        for (t in topics.sortedWith(compareBy({ it.exam.lowercase() }, { it.subject.lowercase() }, { it.name.lowercase() }))) {
            val cells = listOf(
                t.name, t.exam, t.subject, t.chapter,
                iso(t.completedOn), t.totalRevisions.toString(), t.lastRevisedOn?.let { iso(it) } ?: "",
                iso(t.nextDue), RevisionEngine.stageLabel(t.stage, t.maintenanceInterval),
                if (t.archived) "Archived" else "Active", t.lapses.toString(), t.notes,
            )
            sb.append(cells.joinToString(",") { csvCell(it) }).append('\n')
        }
        return sb.toString()
    }

    private fun csvCell(v: String): String {
        val needsQuotes = v.any { it == ',' || it == '"' || it == '\n' || it == '\r' } || v.startsWith(" ")
        // Prevent spreadsheet formula injection from topic names such as "=1+1".
        val safe = if (v.startsWith("=") || v.startsWith("+") || v.startsWith("-") || v.startsWith("@")) "'$v" else v
        return if (needsQuotes) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    private fun iso(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).toString()
    private fun day(iso: String): Long = LocalDate.parse(iso).toEpochDay()
}
