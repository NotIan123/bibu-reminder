package com.gugu.reminder

import android.content.Context
import org.json.JSONArray
import java.time.LocalDate

/** Everything persisted, in one SharedPreferences file shared by app, widget and alarms. */
class TaskRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("gugu", Context.MODE_PRIVATE)

    fun load(): List<HabitTask> {
        val raw = prefs.getString(KEY_TASKS, null) ?: return seed()
        return runCatching {
            val a = JSONArray(raw)
            (0 until a.length()).map { HabitTask.fromJson(a.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }

    fun save(tasks: List<HabitTask>) {
        prefs.edit().putString(KEY_TASKS, JSONArray(tasks.map { it.toJson() }).toString()).apply()
    }

    fun upsert(task: HabitTask) {
        val tasks = load().toMutableList()
        val i = tasks.indexOfFirst { it.id == task.id }
        if (i >= 0) tasks[i] = task else tasks += task
        save(tasks)
    }

    fun delete(id: String) = save(load().filterNot { it.id == id })

    fun toggle(id: String, day: LocalDate = LocalDate.now()) =
        save(load().map { if (it.id == id) it.toggled(day) else it })

    var nickname: String
        get() = prefs.getString(KEY_NICKNAME, "") ?: ""
        set(v) = prefs.edit().putString(KEY_NICKNAME, v).apply()

    /** Bumped by the shuffle button so the app and widget move to the next sticker together. */
    var stickerShuffle: Int
        get() = prefs.getInt(KEY_SHUFFLE, 0)
        set(v) = prefs.edit().putInt(KEY_SHUFFLE, v).apply()

    /** Request codes of alarms we scheduled, so they can be cancelled. */
    var alarmCodes: Set<String>
        get() = prefs.getStringSet(KEY_ALARMS, emptySet()) ?: emptySet()
        set(v) = prefs.edit().putStringSet(KEY_ALARMS, v).apply()

    /** First launch: one example so the widget isn't empty. */
    private fun seed(): List<HabitTask> {
        val example = HabitTask(name = "背单词", emoji = "📚", hour = 21, minute = 0, weekdays = HabitTask.ALL_DAYS)
        save(listOf(example))
        return listOf(example)
    }

    private companion object {
        const val KEY_TASKS = "tasks.v1"
        const val KEY_NICKNAME = "nickname"
        const val KEY_SHUFFLE = "stickerShuffle"
        const val KEY_ALARMS = "alarmCodes"
    }
}
