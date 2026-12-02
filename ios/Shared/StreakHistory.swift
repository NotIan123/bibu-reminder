import Foundation

/// What happened on one calendar day for one task.
enum DayMark: Equatable {
    case done        // completed
    case repaired    // skipped, but made up within the grace days
    case atRisk      // skipped, can still be made up today
    case missed      // skipped and not made up (or nothing to save)
    case broke       // one of the skipped days that broke a streak (drawn with a red ×)
    case today       // today, not done yet
    case off         // not a scheduled day
    case future
    case beforeStart // before the task existed
}

/// Replays a task's history day by day with the same grace rules as `streak(asOf:)`,
/// so the calendar can draw continuous streak bands, repaired days and records.
struct StreakHistory {
    private(set) var marks: [String: DayMark] = [:]
    /// Days that belong to some streak band (done, repaired, and off-days inside a run).
    private(set) var bandDays: Set<String> = []
    /// Days of the streak that is still alive, through today.
    private(set) var currentRun: Set<String> = []
    /// Longest streak ever (done days only, like the streak number).
    private(set) var best = 0

    let start: Date
    let today: Date
    private let calendar: Calendar

    init(task: HabitTask, now: Date = Date(), calendar: Calendar = .current) {
        self.calendar = calendar
        start = calendar.startOfDay(for: task.createdAt)
        today = calendar.startOfDay(for: now)

        var run: [String] = []          // days in the run being built
        var runDone = 0
        var pending: [(key: String, isMiss: Bool)] = [] // off/missed days waiting to see if the run continues
        func closeRun() {
            if !run.isEmpty { bandDays.formUnion(run); best = max(best, runDone) }
            run = []; runDone = 0
        }

        var day = start
        while day <= today {
            let key = DayKey.make(day, calendar: calendar)
            let isToday = day == today
            if !task.isScheduled(on: day, calendar: calendar) {
                marks[key] = .off
                if !run.isEmpty { pending.append((key, false)) }
            } else if task.isDone(on: day, calendar: calendar) {
                marks[key] = .done
                let misses = pending.filter(\.isMiss)
                if !run.isEmpty {
                    for m in misses { marks[m.key] = .repaired }
                    run += pending.map(\.key)
                }
                pending = []
                run.append(key)
                runDone += 1
            } else if isToday {
                marks[key] = .today
            } else {
                marks[key] = .missed
                if !run.isEmpty {
                    pending.append((key, true))
                    if pending.filter(\.isMiss).count > HabitTask.graceMisses {
                        for m in pending where m.isMiss { marks[m.key] = .broke }
                        closeRun()
                        pending = []
                    }
                }
            }
            day = calendar.date(byAdding: .day, value: 1, to: day)!
        }
        if !run.isEmpty {
            // Skips since the last done day can still be made up: the streak is riding on them.
            for m in pending where m.isMiss { marks[m.key] = .atRisk }
            // The live streak reaches all the way to today, even before today is done.
            let todayKey = DayKey.make(today, calendar: calendar)
            run += pending.map(\.key)
            if run.last != todayKey { run.append(todayKey) }
            currentRun = Set(run)
            closeRun()
        }
    }

    func mark(for day: Date) -> DayMark {
        let d = calendar.startOfDay(for: day)
        if d > today { return .future }
        if d < start { return .beforeStart }
        return marks[DayKey.make(d, calendar: calendar)] ?? .off
    }

    func inBand(_ day: Date) -> Bool { bandDays.contains(DayKey.make(day, calendar: calendar)) }
    /// Skipped days covered by the grace rule: drawn as a block of ice.
    func isIce(_ day: Date) -> Bool { [.repaired, .atRisk].contains(mark(for: day)) }
    func inCurrentRun(_ day: Date) -> Bool { currentRun.contains(DayKey.make(day, calendar: calendar)) }

    /// Days of the month containing `date`, padded with nils so the first lands on its weekday.
    func monthGrid(containing date: Date) -> [Date?] {
        let first = calendar.date(from: calendar.dateComponents([.year, .month], from: date))!
        let count = calendar.range(of: .day, in: .month, for: first)!.count
        let lead = (calendar.component(.weekday, from: first) - calendar.firstWeekday + 7) % 7
        return Array(repeating: nil, count: lead)
            + (0..<count).map { calendar.date(byAdding: .day, value: $0, to: first)! }
    }

    func count(_ mark: DayMark, inMonthOf date: Date) -> Int {
        monthGrid(containing: date).compactMap { $0 }.filter { self.mark(for: $0) == mark }.count
    }
}

/// Streak goals shown under the calendar.
enum StreakGoals {
    static let milestones = [3, 7, 14, 30, 50, 100, 365]
    static func next(after streak: Int) -> Int { milestones.first { $0 > streak } ?? (streak / 100 + 1) * 100 }
    static func previous(before goal: Int) -> Int { milestones.last { $0 < goal } ?? 0 }
}
