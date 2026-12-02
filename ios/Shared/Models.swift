import Foundation

/// One thing the user promised to do on certain weekdays.
struct HabitTask: Codable, Identifiable, Hashable {
    var id: UUID = UUID()
    var name: String
    var emoji: String
    var hour: Int
    var minute: Int
    /// Calendar weekdays: 1 = Sunday … 7 = Saturday.
    var weekdays: Set<Int>
    /// Day keys ("yyyy-MM-dd") on which the task was completed.
    var completions: Set<String> = []
    var createdAt: Date = Date()

    static let allDays: Set<Int> = Set(1...7)

    func isScheduled(on date: Date, calendar: Calendar = .current) -> Bool {
        weekdays.contains(calendar.component(.weekday, from: date))
    }

    func isDone(on date: Date, calendar: Calendar = .current) -> Bool {
        completions.contains(DayKey.make(date, calendar: calendar))
    }

    func dueDate(on date: Date, calendar: Calendar = .current) -> Date {
        calendar.date(bySettingHour: hour, minute: minute, second: 0, of: date) ?? date
    }

    mutating func toggle(on date: Date, calendar: Calendar = .current) {
        let key = DayKey.make(date, calendar: calendar)
        if completions.contains(key) { completions.remove(key) } else { completions.insert(key) }
    }

    /// Up to this many missed scheduled days in a row are forgiven once the task is
    /// done again; one more and the streak is really gone.
    static let graceMisses = 2

    /// Consecutive scheduled days completed. Runs of up to `graceMisses` missed days
    /// are bridged (they don't count, but don't break it either). An unfinished
    /// *today* never counts as a miss until midnight.
    func streak(asOf now: Date = Date(), calendar: Calendar = .current) -> Int {
        let today = calendar.startOfDay(for: now)
        let pendingToday = isScheduled(on: today, calendar: calendar) && !isDone(on: today, calendar: calendar)
        let start = pendingToday ? calendar.date(byAdding: .day, value: -1, to: today)! : today
        return countBack(from: start, calendar: calendar)
    }

    /// Where the user stands after skipping: how many scheduled days in a row they've
    /// missed right before today, and what streak is riding on it.
    func streakStatus(asOf now: Date = Date(), calendar: Calendar = .current) -> StreakStatus {
        let earliest = calendar.startOfDay(for: createdAt)
        var day = calendar.date(byAdding: .day, value: -1, to: calendar.startOfDay(for: now))!
        var misses = 0
        var steps = 0
        while day >= earliest && steps < 3660 {
            steps += 1
            if isScheduled(on: day, calendar: calendar) {
                if isDone(on: day, calendar: calendar) { break }
                misses += 1
            }
            day = calendar.date(byAdding: .day, value: -1, to: day)!
        }
        // `day` now sits on the last completed day before the misses (if any).
        let lost = misses > Self.graceMisses ? countBack(from: day, calendar: calendar) : 0
        return StreakStatus(streak: streak(asOf: now, calendar: calendar), missesInARow: misses, lost: lost)
    }

    private func countBack(from start: Date, calendar: Calendar) -> Int {
        let earliest = calendar.startOfDay(for: createdAt)
        var day = start
        var count = 0
        var missRun = 0
        var steps = 0
        while day >= earliest && steps < 3660 {
            steps += 1
            if isScheduled(on: day, calendar: calendar) {
                if isDone(on: day, calendar: calendar) {
                    count += 1
                    missRun = 0
                } else {
                    missRun += 1
                    if missRun > Self.graceMisses { break }
                }
            }
            day = calendar.date(byAdding: .day, value: -1, to: day)!
        }
        return count
    }

    var timeText: String { String(format: "%02d:%02d", hour, minute) }

    var weekdayText: String {
        if weekdays == HabitTask.allDays { return "每天" }
        if weekdays == [2, 3, 4, 5, 6] { return "工作日" }
        if weekdays == [1, 7] { return "周末" }
        let names = ["日", "一", "二", "三", "四", "五", "六"]
        return "周" + weekdays.sorted().map { names[$0 - 1] }.joined(separator: "")
    }
}

struct StreakStatus {
    /// The streak still standing (bridged across up to `graceMisses` missed days).
    let streak: Int
    /// Scheduled days missed in a row right before today.
    let missesInARow: Int
    /// The streak that was lost, once the misses went past the grace days.
    let lost: Int

    var hasMissed: Bool { missesInARow > 0 }
    var isBroken: Bool { missesInARow > HabitTask.graceMisses }
    var isLastChance: Bool { missesInARow == HabitTask.graceMisses }
    /// Days left to do it before the streak is gone, counting today.
    var daysLeft: Int { max(0, HabitTask.graceMisses + 1 - missesInARow) }
}

enum DayKey {
    static func make(_ date: Date, calendar: Calendar = .current) -> String {
        let c = calendar.dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", c.year ?? 0, c.month ?? 0, c.day ?? 0)
    }
}
