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

    /// Consecutive scheduled days completed. An unfinished *today* doesn't break the
    /// streak until midnight — that's exactly the window the guilt trip lives in.
    func streak(asOf now: Date = Date(), calendar: Calendar = .current) -> Int {
        var count = 0
        var day = calendar.startOfDay(for: now)
        if isScheduled(on: day, calendar: calendar) && !isDone(on: day, calendar: calendar) {
            day = calendar.date(byAdding: .day, value: -1, to: day)!
        }
        let earliest = calendar.startOfDay(for: createdAt)
        var steps = 0
        while day >= earliest && steps < 3660 {
            steps += 1
            if isScheduled(on: day, calendar: calendar) {
                guard isDone(on: day, calendar: calendar) else { break }
                count += 1
            }
            day = calendar.date(byAdding: .day, value: -1, to: day)!
        }
        return count
    }

    /// True when the most recent scheduled day before today was skipped.
    func missedLastTime(asOf now: Date = Date(), calendar: Calendar = .current) -> Bool {
        let earliest = calendar.startOfDay(for: createdAt)
        var day = calendar.date(byAdding: .day, value: -1, to: calendar.startOfDay(for: now))!
        for _ in 0..<7 {
            guard day >= earliest else { return false }
            if isScheduled(on: day, calendar: calendar) { return !isDone(on: day, calendar: calendar) }
            day = calendar.date(byAdding: .day, value: -1, to: day)!
        }
        return false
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

enum DayKey {
    static func make(_ date: Date, calendar: Calendar = .current) -> String {
        let c = calendar.dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", c.year ?? 0, c.month ?? 0, c.day ?? 0)
    }
}
