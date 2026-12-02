import Foundation
import UserNotifications

/// Schedules escalating, dated (non-repeating) reminders so a finished task can
/// have the rest of today's nagging cancelled without killing tomorrow's.
enum NotificationScheduler {
    private static let prefix = "gugu."

    /// Offsets from the due time, in minutes, plus a fixed 23:00 last call.
    private static let steps: [(mood: Mood, minutes: Int)] = [(.nudge, 0), (.worried, 60), (.panic, 180)]

    @discardableResult
    static func requestPermission() async -> Bool {
        (try? await UNUserNotificationCenter.current()
            .requestAuthorization(options: [.alert, .sound, .badge])) ?? false
    }

    static func reschedule(tasks: [HabitTask], nickname: String, now: Date = Date()) async {
        let center = UNUserNotificationCenter.current()
        let pending = await center.pendingNotificationRequests()
        center.removePendingNotificationRequests(withIdentifiers:
            pending.map(\.identifier).filter { $0.hasPrefix(prefix) })

        let calendar = Calendar.current
        // iOS keeps at most 64 pending notifications; stay under that.
        let perDay = max(1, tasks.count * 4)
        let daysAhead = max(1, min(7, 60 / perDay))

        for offset in 0..<daysAhead {
            guard let day = calendar.date(byAdding: .day, value: offset, to: calendar.startOfDay(for: now)) else { continue }
            for task in tasks where task.isScheduled(on: day) && !task.isDone(on: day) {
                // Future days: we can't know the streak yet, so skip streak lines.
                let streak = offset == 0 ? task.streak(asOf: now) : 0
                let status = offset == 0 ? task.streakStatus(asOf: now) : nil
                for (mood, fire) in fireTimes(for: task, on: day, calendar: calendar) where fire > now {
                    // After a skipped day, the first reminder talks about the skip (and whether it can be made up).
                    let voice: Mood = mood == .nudge && status?.hasMissed == true ? .bailed : mood
                    let content = UNMutableNotificationContent()
                    content.title = "\(GuiltCopy.notificationTitles[mood] ?? "Bibu") \(task.emoji)"
                    content.body = GuiltCopy.line(mood: voice, task: task, streak: streak, nickname: nickname,
                                                  status: status, seed: "\(task.id)\(DayKey.make(day))\(mood.rawValue)")
                    content.sound = .default
                    if let sticker = StickerLibrary.notificationAttachment(
                        for: voice, seed: "\(task.id)\(DayKey.make(day))") {
                        content.attachments = [sticker]
                    }
                    let comps = calendar.dateComponents([.year, .month, .day, .hour, .minute], from: fire)
                    let request = UNNotificationRequest(
                        identifier: id(task, day, mood),
                        content: content,
                        trigger: UNCalendarNotificationTrigger(dateMatching: comps, repeats: false))
                    try? await center.add(request)
                }
            }
        }
    }

    /// Fires a sample panic notification a few seconds from now.
    static func sendTest(task: HabitTask?, nickname: String) async {
        let content = UNMutableNotificationContent()
        content.title = "\(GuiltCopy.notificationTitles[.panic] ?? "Bibu") \(task?.emoji ?? "")"
        content.body = GuiltCopy.line(mood: .panic, task: task, streak: task?.streak() ?? 0,
                                      nickname: nickname, seed: UUID().uuidString)
        content.sound = .default
        if let sticker = StickerLibrary.notificationAttachment(for: .panic, seed: UUID().uuidString) {
            content.attachments = [sticker]
        }
        let request = UNNotificationRequest(identifier: "\(prefix)test",
                                            content: content,
                                            trigger: UNTimeIntervalNotificationTrigger(timeInterval: 5, repeats: false))
        try? await UNUserNotificationCenter.current().add(request)
    }

    private static func fireTimes(for task: HabitTask, on day: Date, calendar: Calendar) -> [(Mood, Date)] {
        let due = task.dueDate(on: day, calendar: calendar)
        let lastCall = calendar.date(bySettingHour: 23, minute: 0, second: 0, of: day)!
        var times: [(Mood, Date)] = steps.compactMap { step in
            let t = due.addingTimeInterval(Double(step.minutes) * 60)
            return t < lastCall ? (step.mood, t) : nil
        }
        if due < lastCall { times.append((.meltdown, lastCall)) }
        return times
    }

    private static func id(_ task: HabitTask, _ day: Date, _ mood: Mood) -> String {
        "\(prefix)\(task.id.uuidString).\(DayKey.make(day)).\(mood.rawValue)"
    }
}
