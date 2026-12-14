package com.recall.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RevisionEngineTest {

    private val day0 = LocalDate.of(2026, 12, 14).toEpochDay()
    private val expectedOffsets = listOf(1, 3, 5, 8, 12, 17, 24, 32, 42, 55, 70, 90, 120, 150, 180, 210, 240, 270, 300, 330, 360)

    @Test
    fun day0_schedulesRevision1OnDay1() {
        val s = RevisionEngine.initial(day0, day0)
        assertEquals(0, s.stage)
        assertEquals(day0 + 1, s.nextDue)
    }

    @Test
    fun onTimeEasyRevisions_followTheExactLadder() {
        var s = RevisionEngine.initial(day0, day0)
        for ((i, offset) in expectedOffsets.withIndex()) {
            assertEquals("Revision ${i + 1}", day0 + offset, s.nextDue)
            s = RevisionEngine.review(s, Recall.EASY, s.nextDue)
        }
        // After Revision 21 (Day 360): lifetime maintenance, first gap 30 days.
        assertTrue(RevisionEngine.isMaintenance(s.stage))
        assertEquals(day0 + 390, s.nextDue)
    }

    @Test
    fun maintenance_neverExceeds60Days_andNeverEnds() {
        var s = ScheduleState(RevisionEngine.LADDER_SIZE, day0, 30)
        repeat(500) {
            val prev = s.nextDue
            s = RevisionEngine.review(s, Recall.EASY, prev)
            val gap = s.nextDue - prev
            assertTrue("gap $gap", gap in 30..60)
            assertTrue(RevisionEngine.isMaintenance(s.stage))
        }
        assertEquals(60, s.maintenanceInterval)
    }

    @Test
    fun maintenance_partialShrinksInterval_butKeepsMinimum() {
        val s = ScheduleState(RevisionEngine.LADDER_SIZE, day0, 60)
        val r = RevisionEngine.review(s, Recall.PARTIAL, day0)
        assertEquals(day0 + 3, r.nextDue)
        assertEquals(45, r.maintenanceInterval)
        val r2 = RevisionEngine.review(ScheduleState(RevisionEngine.LADDER_SIZE, day0, 30), Recall.PARTIAL, day0)
        assertEquals(30, r2.maintenanceInterval)
    }

    @Test
    fun forgot_schedulesTomorrow_andDropsToShorterSequence() {
        val s = ScheduleState(stage = 10, nextDue = day0, maintenanceInterval = 30)
        val r = RevisionEngine.review(s, Recall.FORGOT, day0)
        assertEquals(day0 + 1, r.nextDue)
        assertEquals(5, r.stage)
        // Rebuilds gradually from the shorter rung.
        val r2 = RevisionEngine.review(r, Recall.EASY, r.nextDue)
        assertEquals(6, r2.stage)
        assertEquals(r.nextDue + (expectedOffsets[6] - expectedOffsets[5]), r2.nextDue)
    }

    @Test
    fun forgot_inMaintenance_leavesMaintenance() {
        val s = ScheduleState(RevisionEngine.LADDER_SIZE, day0, 60)
        val r = RevisionEngine.review(s, Recall.FORGOT, day0)
        assertEquals(day0 + 1, r.nextDue)
        assertEquals(10, r.stage)
        assertEquals(30, r.maintenanceInterval)
    }

    @Test
    fun partial_inLadder_isWithin3Days_andStepsBackOne() {
        for (stage in 0 until RevisionEngine.LADDER_SIZE) {
            val r = RevisionEngine.review(ScheduleState(stage, day0, 30), Recall.PARTIAL, day0)
            assertTrue(r.nextDue - day0 in 1..3)
            assertEquals(maxOf(0, stage - 1), r.stage)
        }
    }

    @Test
    fun lateRevision_isSpacedFromActualRevisionDay() {
        val s = ScheduleState(stage = 3, nextDue = day0 + 8, maintenanceInterval = 30) // Revision 4 due day 8
        val doneLate = day0 + 20
        val r = RevisionEngine.review(s, Recall.EASY, doneLate)
        assertEquals(doneLate + 4, r.nextDue) // 12 - 8 = 4
    }

    @Test
    fun backDatedTopic_isDueTodayNotWeeksOverdue() {
        val today = day0
        val s = RevisionEngine.initial(day0 - 90, today)
        assertEquals(today, s.nextDue)
    }

    @Test
    fun snooze_overdueTopic_countsFromToday() {
        val s = ScheduleState(4, day0 - 5, 30)
        assertEquals(day0 + 1, RevisionEngine.snooze(s, 1, day0).nextDue)
        val future = ScheduleState(4, day0 + 2, 30)
        assertEquals(day0 + 4, RevisionEngine.snooze(future, 2, day0).nextDue)
    }

    @Test
    fun projection_matchesLadder() {
        val p = RevisionEngine.project(RevisionEngine.initial(day0, day0), 23)
        assertEquals(expectedOffsets.map { day0 + it } + listOf(day0 + 390, day0 + 430), p)
    }

    @Test
    fun recallCodes_areStable() {
        assertEquals(Recall.FORGOT, Recall.fromCode(0))
        assertEquals(Recall.PARTIAL, Recall.fromCode(1))
        assertEquals(Recall.EASY, Recall.fromCode(2))
    }

    @Test
    fun corruptedState_isClampedSafely() {
        val r = RevisionEngine.review(ScheduleState(99, day0, 999), Recall.EASY, day0)
        assertTrue(r.nextDue - day0 in 30..60)
    }
}
