package com.recall.app.backup

import com.recall.app.data.LogKind
import com.recall.app.data.RevisionLogEntity
import com.recall.app.data.TopicEntity
import com.recall.app.domain.Recall
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BackupCodecTest {
    private val d0 = LocalDate.of(2026, 12, 14).toEpochDay()
    private val t1 = TopicEntity(7, "Basic Percentage, \"Concepts\"", "SSC CGL", "Mathematics", "Percentage", "Line1\nप्रतिशत", d0, 123L, 3, d0 + 8, 30, d0 + 5, 3, 1, false)
    private val t2 = TopicEntity(9, "=SUM trick", "IGNOU B.Sc.", "", "", "", d0 - 400, 456L, 21, d0 + 40, 50, null, 25, 0, true)
    private val logs = listOf(
        RevisionLogEntity(0, 7, LogKind.CREATED, d0, d0, null, 0, 0, d0 + 1, 1L),
        RevisionLogEntity(0, 7, LogKind.REVISION, d0 + 1, d0 + 1, Recall.EASY.code, 0, 1, d0 + 3, 2L),
    )

    @Test
    fun jsonRoundTrip_preservesEverything() {
        val back = BackupCodec.decode(BackupCodec.encode(listOf(t1, t2), logs, 999L))
        assertEquals(listOf(t1, t2), back.topics)
        assertEquals(logs, back.logs)
        assertEquals(999L, back.exportedAt)
    }

    @Test
    fun invalidFiles_areRejectedWithReadableErrors() {
        for (bad in listOf("not json", "{\"format\":\"other\"}", "{\"format\":\"recall-backup\",\"version\":99,\"topics\":[]}")) {
            val e = runCatching { BackupCodec.decode(bad) }.exceptionOrNull()
            assertTrue(e is IllegalArgumentException)
        }
    }

    @Test
    fun csv_escapesAndNeutralisesFormulas() {
        val csv = BackupCodec.csv(listOf(t1, t2))
        assertTrue(csv.startsWith("﻿Topic,"))
        assertTrue(csv.contains("\"Basic Percentage, \"\"Concepts\"\"\""))
        assertTrue(csv.contains("'=SUM trick"))
    }
}
