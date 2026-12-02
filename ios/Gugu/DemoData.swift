#if DEBUG
import Foundation

/// Launch with `-demoHistory` (debug builds only) to load a few weeks of made-up
/// history, so the streak calendar can be checked without waiting for real days.
enum DemoData {
    static func installIfRequested() {
        guard ProcessInfo.processInfo.arguments.contains("-demoHistory") else { return }
        let cal = Calendar.current
        let today = cal.startOfDay(for: Date())
        func ago(_ n: Int) -> Date { cal.date(byAdding: .day, value: -n, to: today)! }
        func keys(_ days: [Int]) -> Set<String> { Set(days.map { DayKey.make(ago($0)) }) }

        // 40 days ago → today. Broke around day 26–24 ago, skipped 9 ago (made up), today pending.
        let words = Array(27...40) + Array(10...23) + Array(1...8)
        var vocab = HabitTask(name: "背单词", emoji: "📚", hour: 21, minute: 0, weekdays: HabitTask.allDays)
        vocab.createdAt = ago(40)
        vocab.completions = keys(words)

        // Weekdays only, done today already.
        var run = HabitTask(name: "跑步", emoji: "🏃", hour: 7, minute: 30, weekdays: [2, 3, 4, 5, 6])
        run.createdAt = ago(30)
        run.completions = keys(Array(0...30))

        TaskRepository.save([vocab, run])
    }
}
#endif
