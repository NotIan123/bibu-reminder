package com.gugu.reminder

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import java.time.LocalDate

/**
 * Debug builds only: `adb shell am start -n com.gugu.reminder/.MainActivity --ez demoHistory true`
 * loads a few weeks of made-up history, so the streak calendar can be checked without waiting.
 * Same data as ios/Gugu/DemoData.swift.
 */
object DemoData {
    fun installIfRequested(context: Context, intent: Intent?) {
        val debuggable = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        if (!debuggable || intent?.getBooleanExtra("demoHistory", false) != true) return
        val today = LocalDate.now()
        fun keys(days: List<Int>) = days.map { today.minusDays(it.toLong()).toString() }.toSet()

        // 40 days ago → today. Broke around 26–24 days ago, skipped 9 days ago (made up), today pending.
        val vocab = HabitTask(name = "背单词", emoji = "📚", hour = 21, minute = 0, weekdays = HabitTask.ALL_DAYS,
            completions = keys((27..40) + (10..23) + (1..8)), createdAt = today.minusDays(40))
        // Weekdays only, done today already.
        val run = HabitTask(name = "跑步", emoji = "🏃", hour = 7, minute = 30, weekdays = setOf(1, 2, 3, 4, 5),
            completions = keys((0..30).toList()), createdAt = today.minusDays(30))
        TaskRepository(context).save(listOf(vocab, run))
    }
}
