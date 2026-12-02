import Foundation

/// Everything Gugu says. Placeholders: {task} {streak} {name} {time}.
/// Edit freely — lines whose placeholder can't be filled (no nickname yet,
/// streak under 2) are skipped automatically.
enum GuiltCopy {
    static let lines: [Mood: [String]] = [
        .happy: [
            "今天的{task}搞定了。Bibu 决定原谅你之前的所有事。",
            "做完了？真的做完了？Bibu 感动到掉毛。",
            "{streak}天了。比 Bibu 想的还靠谱。",
            "完成！今晚可以安心刷手机了，Bibu 批准。",
            "{name}，干得好。Bibu 就知道没看错人。",
        ],
        .chill: [
            "{time}记得{task}，Bibu 已经在看表了。",
            "还没到{task}的点，Bibu 先去晒会儿太阳。",
            "还没到点，Bibu 先不催。暂时。",
            "今天的{task}，Bibu 会准时来盯。",
        ],
        .nudge: [
            "到点了。{task}，现在。",
            "Bibu 准时来了，你呢？",
            "{task}的时间到了，Bibu 就在这儿等着。",
            "{name}，你是不是忘了什么？",
        ],
        .worried: [
            "一个小时了，{task}还躺在那里。",
            "Bibu 开始担心了。你是出事了，还是就不想做{task}？",
            "你的{streak}天连续记录在发抖。",
            "Bibu 又看了一眼手机。没有消息。",
        ],
        .panic: [
            "{streak}天的连续记录，今晚就要没了。认真的吗？",
            "Bibu 从来没鸽过你。",
            "说好的{task}呢？",
            "认真的吗，{name}。",
            "你忍心让{streak}天就这样没了？",
        ],
        .meltdown: [
            "只剩不到一小时。{streak}天，就这么算了？",
            "Bibu 已经哭了，你看着办。",
            "零点一过，{streak}天清零。Bibu 不想看。",
            "好。没关系。Bibu 自己静一静。",
            "{name}，Bibu 对你很失望。",
        ],
    ]

    /// The "bailed" mood: the task was skipped on the last scheduled day(s).
    /// Up to 2 missed days can still be made up; the 3rd breaks the streak.
    static let canRepair = [
        "昨天你鸽了。{streak}天还在，今天做了就续上。",
        "Bibu 等了你一整天。今天还来得及。",
        "鸽一天还不算，鸽满三天才算。",
        "{task}还在等你回来。",
        "还剩{left}天可以补救，Bibu 帮你数着。",
    ]
    static let lastChance = [
        "最后一天了。今天不做，{streak}天就真的没了。",
        "Bibu 已经替你求了两天情。",
        "{name}，今天是最后的机会。",
        "再鸽一天，{streak}天就清零。",
    ]
    static let broken = [
        "{lost}天，就这样没了。",
        "没关系，Bibu 已经不期待了。",
        "连续记录 Bibu 先收起来了。今天可以从头来。",
        "鸽子都不会鸽这么久。",
        "{name}，Bibu 还在。你呢？",
    ]

    static let notificationTitles: [Mood: String] = [
        .nudge: "Bibu 到点了",
        .worried: "Bibu 有点担心",
        .panic: "Bibu 慌了",
        .meltdown: "Bibu 崩溃了",
    ]

    static let nothingToday = [
        "今天没有安排。Bibu 放假，你也放假。",
        "今天休息。明天 Bibu 照常上班。",
    ]

    /// Picks a line deterministically for (seed) so the widget doesn't flicker
    /// to a new sentence on every refresh.
    static func line(mood: Mood, task: HabitTask?, streak: Int, nickname: String,
                     status: StreakStatus? = nil, seed: String) -> String {
        var pool: [String]
        if task == nil && mood == .chill {
            pool = nothingToday
        } else if mood == .bailed, let status {
            pool = status.isBroken ? broken : status.isLastChance ? lastChance : canRepair
        } else {
            pool = lines[mood] ?? []
        }
        let lost = status?.lost ?? 0
        let usable = pool.filter { line in
            if line.contains("{name}") && nickname.isEmpty { return false }
            if line.contains("{streak}") && streak < 2 { return false }
            if line.contains("{lost}") && lost < 2 { return false }
            if line.contains("{task}") && task == nil { return false }
            return true
        }
        if !usable.isEmpty { pool = usable }
        guard !pool.isEmpty else { return "" }
        let pick = pool[stableHash(seed) % pool.count]
        return fill(pick, task: task, streak: streak, nickname: nickname)
            .replacingOccurrences(of: "{lost}", with: "\(lost)")
            .replacingOccurrences(of: "{left}", with: "\(status?.daysLeft ?? 0)")
    }

    static func fill(_ text: String, task: HabitTask?, streak: Int, nickname: String) -> String {
        text
            .replacingOccurrences(of: "{task}", with: task?.name ?? "")
            .replacingOccurrences(of: "{streak}", with: "\(streak)")
            .replacingOccurrences(of: "{name}", with: nickname)
            .replacingOccurrences(of: "{time}", with: task?.timeText ?? "")
    }

    /// `String.hashValue` is randomized per process; this one isn't.
    static func stableHash(_ s: String) -> Int {
        var h: UInt64 = 1469598103934665603
        for b in s.utf8 { h = (h ^ UInt64(b)) &* 1099511628211 }
        return Int(h % UInt64(Int.max))
    }
}
