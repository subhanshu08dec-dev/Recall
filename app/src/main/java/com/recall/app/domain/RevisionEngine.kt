package com.recall.app.domain

import kotlin.math.max
import kotlin.math.min

/**
 * How well a topic was recalled during a revision.
 * The numeric [code] is what is stored in the database and in backups, so it must never change.
 */
enum class Recall(val code: Int, val label: String) {
    FORGOT(0, "Forgot"),
    PARTIAL(1, "Partial"),
    EASY(2, "Easy");

    companion object {
        fun fromCode(code: Int): Recall? = entries.firstOrNull { it.code == code }
    }
}

/**
 * The scheduling state of one topic. All dates are local calendar dates stored as
 * epoch days (days since 1970-01-01), so they never shift when the time zone changes.
 *
 * @param stage number of ladder steps completed (0..[RevisionEngine.LADDER_SIZE]).
 *              When it equals LADDER_SIZE the topic is in lifetime maintenance mode.
 * @param nextDue epoch day on which the next revision is due.
 * @param maintenanceInterval interval in days used in maintenance mode (30..60).
 */
data class ScheduleState(
    val stage: Int,
    val nextDue: Long,
    val maintenanceInterval: Int,
)

/**
 * Deterministic, offline spaced-repetition engine. No randomness, no network, no AI.
 *
 * Ladder (days after Day 0): 1, 3, 5, 8, 12, 17, 24, 32, 42, 55, 70, 90, 120, 150, 180,
 * 210, 240, 270, 300, 330, 360. Then lifetime maintenance every 30–60 days, forever.
 *
 * Intervals are always measured from the day the revision was actually done, so a late
 * revision keeps healthy spacing instead of producing a pile of back-to-back reviews.
 */
object RevisionEngine {

    val OFFSETS: IntArray = intArrayOf(
        0, 1, 3, 5, 8, 12, 17, 24, 32, 42, 55, 70, 90, 120, 150, 180, 210, 240, 270, 300, 330, 360,
    )

    /** Number of revisions in the initial ladder (21). */
    val LADDER_SIZE: Int = OFFSETS.size - 1

    const val MAINTENANCE_MIN = 30
    const val MAINTENANCE_MAX = 60
    const val MAINTENANCE_STEP_UP = 10
    const val MAINTENANCE_STEP_DOWN = 15
    const val FORGOT_DELAY = 1
    const val PARTIAL_DELAY = 3

    fun isMaintenance(stage: Int): Boolean = stage >= LADDER_SIZE

    /** Days between ladder revision [stage] and revision [stage] + 1. Valid for stage in 0 until LADDER_SIZE. */
    fun ladderGap(stage: Int): Int {
        require(stage in 0 until LADDER_SIZE) { "stage $stage outside ladder" }
        return OFFSETS[stage + 1] - OFFSETS[stage]
    }

    /**
     * Schedule for a newly added topic completed on [completedOn].
     * Revision 1 is due on Day 1. For a topic back-dated far into the past, Revision 1 is
     * due today rather than appearing as weeks overdue.
     */
    fun initial(completedOn: Long, today: Long): ScheduleState {
        val due = completedOn + OFFSETS[1]
        return ScheduleState(stage = 0, nextDue = max(due, today), maintenanceInterval = MAINTENANCE_MIN)
    }

    /** Interval the topic would get after an EASY review at [stage]. */
    fun easyInterval(stage: Int, maintenanceInterval: Int): Int {
        val next = stage + 1
        return when {
            isMaintenance(stage) -> min(MAINTENANCE_MAX, maintenanceInterval + MAINTENANCE_STEP_UP)
            next >= LADDER_SIZE -> MAINTENANCE_MIN
            else -> ladderGap(next)
        }
    }

    /** Apply the result of a revision done on [reviewedOn]. */
    fun review(state: ScheduleState, recall: Recall, reviewedOn: Long): ScheduleState {
        val stage = state.stage.coerceIn(0, LADDER_SIZE)
        val maint = state.maintenanceInterval.coerceIn(MAINTENANCE_MIN, MAINTENANCE_MAX)
        return when (recall) {
            Recall.EASY -> {
                if (isMaintenance(stage)) {
                    val iv = easyInterval(stage, maint)
                    ScheduleState(LADDER_SIZE, reviewedOn + iv, iv)
                } else {
                    val newStage = stage + 1
                    if (newStage >= LADDER_SIZE) {
                        ScheduleState(LADDER_SIZE, reviewedOn + MAINTENANCE_MIN, MAINTENANCE_MIN)
                    } else {
                        ScheduleState(newStage, reviewedOn + ladderGap(newStage), maint)
                    }
                }
            }

            Recall.PARTIAL -> {
                if (isMaintenance(stage)) {
                    val iv = max(MAINTENANCE_MIN, maint - MAINTENANCE_STEP_DOWN)
                    ScheduleState(LADDER_SIZE, reviewedOn + PARTIAL_DELAY, iv)
                } else {
                    // Never schedule later than an EASY answer would have; never more than 3 days.
                    val delay = min(PARTIAL_DELAY, easyInterval(stage, maint))
                    ScheduleState(max(0, stage - 1), reviewedOn + delay, maint)
                }
            }

            Recall.FORGOT -> ScheduleState(stage / 2, reviewedOn + FORGOT_DELAY, MAINTENANCE_MIN)
        }
    }

    /** Postpone without counting a revision. Snoozing an overdue topic counts from today. */
    fun snooze(state: ScheduleState, days: Int, today: Long): ScheduleState =
        state.copy(nextDue = max(state.nextDue, today) + days.coerceAtLeast(1))

    /** Manually move the next revision to [date]. */
    fun reschedule(state: ScheduleState, date: Long): ScheduleState = state.copy(nextDue = date)

    /** Projected future revision dates assuming every future revision is EASY and on time. */
    fun project(state: ScheduleState, count: Int): List<Long> {
        val out = ArrayList<Long>(count)
        var s = state
        repeat(count) {
            out += s.nextDue
            s = review(s, Recall.EASY, s.nextDue)
        }
        return out
    }

    fun overdueDays(nextDue: Long, today: Long): Long = max(0L, today - nextDue)

    fun stageLabel(stage: Int, maintenanceInterval: Int): String =
        if (isMaintenance(stage)) "Lifetime maintenance · every $maintenanceInterval days"
        else "Ladder step ${stage + 1} of $LADDER_SIZE"
}
