package com.gugu.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Same scenarios as the iOS history test. 2026-11-01 is a Sunday. */
class StreakHistoryTest {
    private val day1 = LocalDate.of(2026, 11, 1)
    private fun d(n: Int) = day1.plusDays(n - 1L)
    private fun task(vararg done: Int, weekdays: Set<Int> = HabitTask.ALL_DAYS) = HabitTask(
        name = "t", emoji = "x", hour = 9, minute = 0, weekdays = weekdays,
        completions = done.map { d(it).toString() }.toSet(), createdAt = d(1),
    )
    private fun marks(h: StreakHistory, r: IntRange) = r.joinToString("") {
        when (h.mark(d(it))) {
            DayMark.DONE -> "D"; DayMark.REPAIRED -> "R"; DayMark.AT_RISK -> "?"; DayMark.MISSED -> "x"; DayMark.BROKE -> "X"
            DayMark.TODAY -> "T"; DayMark.OFF -> "-"; DayMark.FUTURE -> "f"; DayMark.BEFORE_START -> "b"
        }
    }

    @Test fun repaired() {
        val t = task(1, 2, 3, 5)
        val h = StreakHistory(t, d(6))
        assertEquals("DDDRDT", marks(h, 1..6))
        assertTrue((1..6).all { h.inBand(d(it)) && h.inCurrentRun(d(it)) }) // band reaches today
        assertEquals(4, h.best)
        assertEquals(t.streak(d(6)), h.best)
    }

    @Test fun atRisk() {
        val h = StreakHistory(task(1, 2, 3), d(6))
        assertEquals("DDD??T", marks(h, 1..6))
        assertTrue(h.isIce(d(4)) && h.isIce(d(5)) && h.inCurrentRun(d(6)))
    }

    @Test fun longBreakOnlyCrossesThreeDays() =
        assertEquals("DDDXXXxx", marks(StreakHistory(task(1, 2, 3), d(9)), 1..8))

    @Test fun broken() {
        val h = StreakHistory(task(1, 2, 3, 7), d(8))
        assertEquals("DDDXXXDT", marks(h, 1..8))
        assertTrue(h.inBand(d(2)) && !h.inCurrentRun(d(2)) && h.inCurrentRun(d(7)))
        assertEquals(3, h.best)
    }

    @Test fun weekendsJoinTheBand() {
        val t = task(2, 3, 4, 5, 6, 9, weekdays = setOf(1, 2, 3, 4, 5)) // ISO Mon–Fri
        val h = StreakHistory(t, d(10))
        assertEquals("-DDDDD--DT", marks(h, 1..10))
        assertTrue(h.inBand(d(7)) && h.inBand(d(8)))
        assertEquals(6, h.best)
        assertEquals(t.streak(d(10)), 6)
    }

    @Test fun monthGrid() {
        val grid = StreakHistory(task(), d(1)).monthGrid(YearMonth.of(2026, 11))
        assertEquals(6, grid.takeWhile { it == null }.size) // Monday-first: Sunday sits in column 7
        assertEquals(30, grid.filterNotNull().size)
    }
}
