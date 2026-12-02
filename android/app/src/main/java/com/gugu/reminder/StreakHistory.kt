package com.gugu.reminder

import java.time.LocalDate
import java.time.YearMonth

/** What happened on one calendar day for one task. BROKE = a skipped day that broke a streak (red ×). */
enum class DayMark { DONE, REPAIRED, AT_RISK, MISSED, BROKE, TODAY, OFF, FUTURE, BEFORE_START }

/**
 * Replays a task's history day by day with the same grace rules as [HabitTask.streak],
 * so the calendar can draw continuous streak bands, repaired days and records.
 * Mirrors ios/Shared/StreakHistory.swift.
 */
class StreakHistory(task: HabitTask, val today: LocalDate = LocalDate.now()) {
    private val marks = HashMap<LocalDate, DayMark>()
    private val bandDays = HashSet<LocalDate>()
    private var currentRun: Set<LocalDate> = emptySet()
    var best = 0
        private set
    val start: LocalDate = task.createdAt

    init {
        val run = ArrayList<LocalDate>()
        var runDone = 0
        val pending = ArrayList<Pair<LocalDate, Boolean>>() // (day, isMiss) waiting to see if the run continues
        fun closeRun() {
            if (run.isNotEmpty()) { bandDays += run; best = maxOf(best, runDone) }
            run.clear(); runDone = 0
        }

        var day = start
        while (!day.isAfter(today)) {
            when {
                !task.isScheduled(day) -> {
                    marks[day] = DayMark.OFF
                    if (run.isNotEmpty()) pending += day to false
                }
                task.isDone(day) -> {
                    marks[day] = DayMark.DONE
                    if (run.isNotEmpty()) {
                        pending.filter { it.second }.forEach { marks[it.first] = DayMark.REPAIRED }
                        run += pending.map { it.first }
                    }
                    pending.clear()
                    run += day
                    runDone++
                }
                day == today -> marks[day] = DayMark.TODAY
                else -> {
                    marks[day] = DayMark.MISSED
                    if (run.isNotEmpty()) {
                        pending += day to true
                        if (pending.count { it.second } > HabitTask.GRACE_MISSES) {
                            pending.filter { it.second }.forEach { marks[it.first] = DayMark.BROKE }
                            closeRun(); pending.clear()
                        }
                    }
                }
            }
            day = day.plusDays(1)
        }
        if (run.isNotEmpty()) {
            // Skips since the last done day can still be made up: the streak is riding on them.
            pending.filter { it.second }.forEach { marks[it.first] = DayMark.AT_RISK }
            // The live streak reaches all the way to today, even before today is done.
            run += pending.map { it.first }
            if (run.last() != today) run += today
            currentRun = run.toSet()
            closeRun()
        }
    }

    fun mark(day: LocalDate): DayMark = when {
        day.isAfter(today) -> DayMark.FUTURE
        day.isBefore(start) -> DayMark.BEFORE_START
        else -> marks[day] ?: DayMark.OFF
    }

    fun inBand(day: LocalDate) = day in bandDays
    fun inCurrentRun(day: LocalDate) = day in currentRun
    /** Skipped days covered by the grace rule: drawn as a block of ice. */
    fun isIce(day: LocalDate) = mark(day) == DayMark.REPAIRED || mark(day) == DayMark.AT_RISK

    /** Days of [month], padded with nulls so the 1st lands on its weekday (weeks start Monday). */
    fun monthGrid(month: YearMonth): List<LocalDate?> {
        val first = month.atDay(1)
        val lead = first.dayOfWeek.value - 1
        return List(lead) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
    }

    fun count(mark: DayMark, month: YearMonth) =
        (1..month.lengthOfMonth()).count { mark(month.atDay(it)) == mark }
}

/** Streak goals shown under the calendar. */
object StreakGoals {
    val milestones = listOf(3, 7, 14, 30, 50, 100, 365)
    fun next(after: Int) = milestones.firstOrNull { it > after } ?: ((after / 100 + 1) * 100)
    fun previous(before: Int) = milestones.lastOrNull { it < before } ?: 0
}
