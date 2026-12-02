package com.gugu.reminder

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Streak repair rules: up to 2 missed days in a row can be made up; the 3rd breaks it. */
class StreakTest {
    private val day1 = LocalDate.of(2026, 11, 1)
    private fun d(n: Int) = day1.plusDays(n - 1L)
    private fun task(vararg done: Int) = HabitTask(
        name = "t", emoji = "x", hour = 9, minute = 0, weekdays = HabitTask.ALL_DAYS,
        completions = done.map { d(it).toString() }.toSet(), createdAt = d(1),
    )

    private fun check(t: HabitTask, day: Int, streak: Int, misses: Int, broken: Boolean, lost: Int = 0) {
        val s = t.streakStatus(d(day))
        assertEquals("streak", streak, s.streak)
        assertEquals("misses", misses, s.missesInARow)
        assertEquals("broken", broken, s.isBroken)
        assertEquals("lost", lost, s.lost)
    }

    @Test fun missedDay4_stillPendingDay5() = check(task(1, 2, 3), 5, streak = 3, misses = 1, broken = false)
    @Test fun missedDay4_doneDay5_continues() = check(task(1, 2, 3, 5), 5, streak = 4, misses = 1, broken = false)
    @Test fun afterRepair_nextDay() = check(task(1, 2, 3, 5), 6, streak = 4, misses = 0, broken = false)
    @Test fun twoMisses_lastChance() = check(task(1, 2, 3), 6, streak = 3, misses = 2, broken = false)
    @Test fun twoMisses_repaired() = check(task(1, 2, 3, 6), 6, streak = 4, misses = 2, broken = false)
    @Test fun threeMisses_broken() = check(task(1, 2, 3), 7, streak = 0, misses = 3, broken = true, lost = 3)
    @Test fun afterBreak_restart() = check(task(1, 2, 3, 7), 7, streak = 1, misses = 3, broken = true, lost = 3)
    @Test fun everyDay() = check(task(1, 2, 3, 4, 5), 5, streak = 5, misses = 0, broken = false)

    @Test fun moods() {
        assertEquals(Mood.BAILED, task(1, 2, 3).mood(d(5).atTime(8, 0)))
        assertEquals(Mood.HAPPY, task(1, 2, 3, 5).mood(d(5).atTime(8, 0)))
        assertEquals(Mood.CHILL, task(1, 2, 3, 4).mood(d(5).atTime(8, 0)))
    }
}
