import SwiftUI

/// How Bibu feels, from proud to falling apart.
enum Mood: Int, Comparable, CaseIterable, Identifiable {
    // Order matters: a later case is "more upset" when picking which task to talk about.
    case happy, chill, bailed, nudge, worried, panic, meltdown

    var id: Int { rawValue }

    /// Matches the keys in stickers.json.
    var key: String {
        switch self {
        case .happy: "happy"
        case .chill: "chill"
        case .bailed: "bailed"
        case .nudge: "nudge"
        case .worried: "worried"
        case .panic: "panic"
        case .meltdown: "meltdown"
        }
    }
    static func < (a: Mood, b: Mood) -> Bool { a.rawValue < b.rawValue }

    var label: String {
        switch self {
        case .happy: "满意"
        case .chill: "等着"
        case .bailed: "鸽了"
        case .nudge: "盯着你"
        case .worried: "担心"
        case .panic: "慌了"
        case .meltdown: "崩溃"
        }
    }

    var background: Color {
        switch self {
        case .happy: Color(hex: 0x3DBE84)
        case .chill: Color(hex: 0x4FA3E3)
        case .bailed: Color(hex: 0x6E6A78)
        case .nudge: Color(hex: 0xF4C542)
        case .worried: Color(hex: 0xF2903F)
        case .panic: Color(hex: 0xE5534B)
        case .meltdown: Color(hex: 0x7A4BD3)
        }
    }

    var foreground: Color { self == .nudge ? Color(hex: 0x3B2F05) : .white }
}

extension HabitTask {
    /// nil when the task isn't scheduled on this day.
    func mood(at now: Date, calendar: Calendar = .current) -> Mood? {
        guard isScheduled(on: now, calendar: calendar) else { return nil }
        if isDone(on: now, calendar: calendar) { return .happy }
        // Skipped last time: stay "bailed" all day until it's done (the reminders still escalate).
        if streakStatus(asOf: now, calendar: calendar).hasMissed { return .bailed }
        let late = now.timeIntervalSince(dueDate(on: now, calendar: calendar)) / 60
        guard late >= 0 else { return .chill }
        let hour = calendar.component(.hour, from: now)
        if hour >= 23 { return .meltdown }
        if late >= 180 || (hour >= 22 && late >= 30) { return .panic }
        if late >= 60 { return .worried }
        return .nudge
    }
}

/// What the home screen should show right now.
struct DaySummary {
    let mood: Mood
    /// The unfinished task Gugu is most upset about (or nil if everything's done).
    let focus: HabitTask?
    let today: [HabitTask]
    let doneCount: Int
    let streak: Int

    static func make(tasks: [HabitTask], now: Date = Date(), calendar: Calendar = .current) -> DaySummary {
        let today = tasks
            .filter { $0.isScheduled(on: now, calendar: calendar) }
            .sorted { ($0.hour, $0.minute) < ($1.hour, $1.minute) }
        let pending = today.filter { !$0.isDone(on: now, calendar: calendar) }
        let focus = pending.max { a, b in
            let ma = a.mood(at: now, calendar: calendar) ?? .chill
            let mb = b.mood(at: now, calendar: calendar) ?? .chill
            if ma != mb { return ma < mb }
            return (a.hour, a.minute) > (b.hour, b.minute) // earlier due wins a tie
        }
        let mood: Mood
        if today.isEmpty { mood = .chill }
        else if let focus { mood = focus.mood(at: now, calendar: calendar) ?? .chill }
        else { mood = .happy }
        let streak = focus?.streak(asOf: now, calendar: calendar)
            ?? today.map { $0.streak(asOf: now, calendar: calendar) }.max()
            ?? 0
        return DaySummary(mood: mood, focus: focus, today: today,
                          doneCount: today.count - pending.count, streak: streak)
    }
}

extension Color {
    init(hex: UInt32, opacity: Double = 1) {
        self.init(.sRGB,
                  red: Double((hex >> 16) & 0xFF) / 255,
                  green: Double((hex >> 8) & 0xFF) / 255,
                  blue: Double(hex & 0xFF) / 255,
                  opacity: opacity)
    }
}
