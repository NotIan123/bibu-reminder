package com.gugu.reminder

import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.UUID

/** One thing the user promised to do on certain weekdays. Mirrors the iOS HabitTask. */
data class HabitTask(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val emoji: String,
    val hour: Int,
    val minute: Int,
    /** ISO weekdays: 1 = Monday … 7 = Sunday. */
    val weekdays: Set<Int>,
    val completions: Set<String> = emptySet(),
    val createdAt: LocalDate = LocalDate.now(),
) {
    fun isScheduled(day: LocalDate) = day.dayOfWeek.value in weekdays
    fun isDone(day: LocalDate) = day.toString() in completions
    fun due(day: LocalDate): LocalDateTime = day.atTime(hour, minute)
    val timeText get() = "%02d:%02d".format(hour, minute)

    fun toggled(day: LocalDate): HabitTask {
        val key = day.toString()
        return copy(completions = if (key in completions) completions - key else completions + key)
    }

    /** Consecutive scheduled days done. An unfinished today doesn't break it until midnight. */
    fun streak(today: LocalDate = LocalDate.now()): Int {
        var day = today
        if (isScheduled(day) && !isDone(day)) day = day.minusDays(1)
        var count = 0
        var steps = 0
        while (!day.isBefore(createdAt) && steps < 3660) {
            steps++
            if (isScheduled(day)) {
                if (!isDone(day)) break
                count++
            }
            day = day.minusDays(1)
        }
        return count
    }

    fun missedLastTime(today: LocalDate = LocalDate.now()): Boolean {
        var day = today.minusDays(1)
        repeat(7) {
            if (day.isBefore(createdAt)) return false
            if (isScheduled(day)) return !isDone(day)
            day = day.minusDays(1)
        }
        return false
    }

    val weekdayText: String
        get() = when (weekdays) {
            ALL_DAYS -> "每天"
            setOf(1, 2, 3, 4, 5) -> "工作日"
            setOf(6, 7) -> "周末"
            else -> "周" + weekdays.sorted().joinToString("") { DAY_NAMES[it - 1] }
        }

    /** null when not scheduled on this day. */
    fun mood(now: LocalDateTime): Mood? {
        val day = now.toLocalDate()
        if (!isScheduled(day)) return null
        if (isDone(day)) return Mood.HAPPY
        val late = ChronoUnit.MINUTES.between(due(day), now)
        if (late < 0) return Mood.CHILL
        return when {
            now.hour >= 23 -> Mood.MELTDOWN
            late >= 180 || (now.hour >= 22 && late >= 30) -> Mood.PANIC
            late >= 60 -> Mood.WORRIED
            else -> Mood.NUDGE
        }
    }

    fun toJson() = JSONObject().apply {
        put("id", id); put("name", name); put("emoji", emoji)
        put("hour", hour); put("minute", minute)
        put("weekdays", JSONArray(weekdays.toList()))
        put("completions", JSONArray(completions.toList()))
        put("createdAt", createdAt.toString())
    }

    companion object {
        val ALL_DAYS = (1..7).toSet()
        val DAY_NAMES = listOf("一", "二", "三", "四", "五", "六", "日")

        fun fromJson(o: JSONObject) = HabitTask(
            id = o.getString("id"),
            name = o.getString("name"),
            emoji = o.getString("emoji"),
            hour = o.getInt("hour"),
            minute = o.getInt("minute"),
            weekdays = o.getJSONArray("weekdays").let { a -> (0 until a.length()).map { a.getInt(it) }.toSet() },
            completions = o.getJSONArray("completions").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() },
            createdAt = LocalDate.parse(o.getString("createdAt")),
        )
    }
}

enum class Mood(val key: String, val label: String, val background: Color, val foreground: Color) {
    HAPPY("happy", "满意", Color(0xFF3DBE84), Color.White),
    CHILL("chill", "等着", Color(0xFF4FA3E3), Color.White),
    NUDGE("nudge", "盯着你", Color(0xFFF4C542), Color(0xFF3B2F05)),
    WORRIED("worried", "担心", Color(0xFFF2903F), Color.White),
    PANIC("panic", "慌了", Color(0xFFE5534B), Color.White),
    MELTDOWN("meltdown", "崩溃", Color(0xFF7A4BD3), Color.White),
}

/** What the home screen should show right now. */
data class DaySummary(
    val mood: Mood,
    val focus: HabitTask?,
    val today: List<HabitTask>,
    val doneCount: Int,
    val streak: Int,
) {
    companion object {
        fun make(tasks: List<HabitTask>, now: LocalDateTime = LocalDateTime.now()): DaySummary {
            val day = now.toLocalDate()
            val today = tasks.filter { it.isScheduled(day) }.sortedBy { LocalTime.of(it.hour, it.minute) }
            val pending = today.filter { !it.isDone(day) }
            // Worst mood wins; on a tie, the earlier-due task.
            val focus = pending.maxWithOrNull(
                compareBy<HabitTask> { it.mood(now) ?: Mood.CHILL }.thenByDescending { it.hour * 60 + it.minute }
            )
            val mood = when {
                today.isEmpty() -> Mood.CHILL
                focus != null -> focus.mood(now) ?: Mood.CHILL
                else -> Mood.HAPPY
            }
            val streak = focus?.streak(day) ?: today.maxOfOrNull { it.streak(day) } ?: 0
            return DaySummary(mood, focus, today, today.size - pending.size, streak)
        }
    }
}
