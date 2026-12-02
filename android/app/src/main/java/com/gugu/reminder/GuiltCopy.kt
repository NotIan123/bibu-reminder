package com.gugu.reminder

/** Same lines as the iOS app. Placeholders: {task} {streak} {name} {time}. */
object GuiltCopy {
    private val lines = mapOf(
        Mood.HAPPY to listOf(
            "今天的{task}搞定了。Bibu 决定原谅你之前的所有事。",
            "做完了？真的做完了？Bibu 感动到掉毛。",
            "{streak}天了。比 Bibu 想的还靠谱。",
            "完成！今晚可以安心刷手机了，Bibu 批准。",
            "{name}，干得好。Bibu 就知道没看错人。",
        ),
        Mood.CHILL to listOf(
            "{time}记得{task}，Bibu 已经在看表了。",
            "还没到{task}的点，Bibu 先去晒会儿太阳。",
            "还没到点，Bibu 先不催。暂时。",
            "今天的{task}，Bibu 会准时来盯。",
        ),
        Mood.NUDGE to listOf(
            "到点了。{task}，现在。",
            "Bibu 准时来了，你呢？",
            "{task}的时间到了，Bibu 就在这儿等着。",
            "{name}，你是不是忘了什么？",
        ),
        Mood.WORRIED to listOf(
            "一个小时了，{task}还躺在那里。",
            "Bibu 开始担心了。你是出事了，还是就不想做{task}？",
            "你的{streak}天连续记录在发抖。",
            "Bibu 又看了一眼手机。没有消息。",
        ),
        Mood.PANIC to listOf(
            "{streak}天的连续记录，今晚就要没了。认真的吗？",
            "Bibu 从来没鸽过你。",
            "说好的{task}呢？",
            "认真的吗，{name}。",
            "你忍心让{streak}天就这样没了？",
        ),
        Mood.MELTDOWN to listOf(
            "只剩不到一小时。{streak}天，就这么算了？",
            "Bibu 已经哭了，你看着办。",
            "零点一过，{streak}天清零。Bibu 不想看。",
            "好。没关系。Bibu 自己静一静。",
            "{name}，Bibu 对你很失望。",
        ),
    )
    // The "bailed" mood: up to 2 missed days can still be made up; the 3rd breaks the streak.
    private val canRepair = listOf(
        "昨天你鸽了。{streak}天还在，今天做了就续上。",
        "Bibu 等了你一整天。今天还来得及。",
        "鸽一天还不算，鸽满三天才算。",
        "{task}还在等你回来。",
        "还剩{left}天可以补救，Bibu 帮你数着。",
    )
    private val lastChance = listOf(
        "最后一天了。今天不做，{streak}天就真的没了。",
        "Bibu 已经替你求了两天情。",
        "{name}，今天是最后的机会。",
        "再鸽一天，{streak}天就清零。",
    )
    private val broken = listOf(
        "{lost}天，就这样没了。",
        "没关系，Bibu 已经不期待了。",
        "连续记录 Bibu 先收起来了。今天可以从头来。",
        "鸽子都不会鸽这么久。",
        "{name}，Bibu 还在。你呢？",
    )
    private val nothingToday = listOf(
        "今天没有安排。Bibu 放假，你也放假。",
        "今天休息。明天 Bibu 照常上班。",
    )
    val notificationTitles = mapOf(
        Mood.NUDGE to "Bibu 到点了",
        Mood.WORRIED to "Bibu 有点担心",
        Mood.PANIC to "Bibu 慌了",
        Mood.MELTDOWN to "Bibu 崩溃了",
    )

    fun line(mood: Mood, task: HabitTask?, streak: Int, nickname: String,
             status: StreakStatus? = null, seed: String): String {
        var pool = when {
            task == null && mood == Mood.CHILL -> nothingToday
            mood == Mood.BAILED && status != null -> when {
                status.isBroken -> broken
                status.isLastChance -> lastChance
                else -> canRepair
            }
            else -> lines[mood].orEmpty()
        }
        val lost = status?.lost ?: 0
        val usable = pool.filter { l ->
            !(l.contains("{name}") && nickname.isEmpty()) &&
                !(l.contains("{streak}") && streak < 2) &&
                !(l.contains("{lost}") && lost < 2) &&
                !(l.contains("{task}") && task == null)
        }
        if (usable.isNotEmpty()) pool = usable
        if (pool.isEmpty()) return ""
        return pool[stableHash(seed) % pool.size]
            .replace("{task}", task?.name ?: "")
            .replace("{streak}", streak.toString())
            .replace("{name}", nickname)
            .replace("{time}", task?.timeText ?: "")
            .replace("{lost}", lost.toString())
            .replace("{left}", (status?.daysLeft ?: 0).toString())
    }

    /** FNV-1a, so the same seed picks the same line on every launch. */
    fun stableHash(s: String): Int {
        var h = 0xcbf29ce484222325uL
        for (b in s.toByteArray()) h = (h xor b.toUByte().toULong()) * 0x100000001b3uL
        return (h % Int.MAX_VALUE.toULong()).toInt()
    }
}
