package com.recall.app.ui

import com.recall.app.data.TopicEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class GroupingTest {

    private fun topic(id: Long, name: String, subject: String, chapter: String, due: Long = 10L) = TopicEntity(
        id = id, name = name, exam = "", subject = subject, chapter = chapter, notes = "",
        completedOn = 1L, createdAt = id, stage = 0, nextDue = due, maintenanceInterval = 30,
        totalRevisions = 0, lapses = 0, lastRevisedOn = null, archived = false,
    )

    @Test fun lectureNumbersAreMerged() {
        assertEquals("Lecture 2, 3, 4, 5", lectureTitle(listOf("Lecture 5", "Lecture 2", "Lecture 4", "Lecture 3")))
    }

    @Test fun lectureNumbersSortNaturally() {
        assertEquals("Lecture 2, 10", lectureTitle(listOf("Lecture 10", "Lecture 2")))
    }

    @Test fun plainNamesStayAsTheyAre() {
        assertEquals("Percentage · Profit and Loss", lectureTitle(listOf("Profit and Loss", "Percentage")))
    }

    @Test fun mixedNamesKeepBothKinds() {
        assertEquals("Lecture 1, 2 · Intro", lectureTitle(listOf("Intro", "Lecture 2", "Lecture 1")))
    }

    @Test fun subjectsMergeIgnoringCaseAndSpacing() {
        val list = listOf(topic(1, "a", "History", "x"), topic(2, "b", " history ", "x"), topic(3, "c", "HISTORY", "x"))
        val groups = groupByLabel(list, NO_SUBJECT) { it.subject }
        assertEquals(1, groups.size)
        assertEquals(3, groups[0].items.size)
    }

    @Test fun revisionCardsGroupByChapterWithinSubject() {
        val today = 10L
        val list = listOf(
            topic(1, "Lecture 2", "History", "Indus Valley Civilization"),
            topic(2, "Lecture 3", "history", "indus valley civilization"),
            topic(3, "Lecture 1", "History", "Vedic Age"),
            topic(4, "Ratio", "Maths", "Ratio"),
            topic(5, "Later", "History", "Vedic Age", due = 20L),
        )
        val groups = buildRevisionGroups(list, today)
        assertEquals(3, groups.size)
        val indus = groups.first { it.chapter.equals("Indus Valley Civilization", true) }
        assertEquals(listOf("Lecture 2", "Lecture 3"), indus.topics.map { it.name })
        assertEquals(1, groups.first { it.chapter == "Vedic Age" }.topics.size)
    }
}
