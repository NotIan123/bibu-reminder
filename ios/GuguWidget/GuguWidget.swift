import SwiftUI
import WidgetKit
import AppIntents

struct GuguEntry: TimelineEntry {
    let date: Date
    let tasks: [HabitTask]
    let nickname: String

    var useStickers = TaskRepository.useStickers()
    var shuffle = TaskRepository.stickerShuffle()

    var summary: DaySummary { DaySummary.make(tasks: tasks, now: date) }

    func avatar(_ mood: Mood, size: CGFloat) -> some View {
        MoodAvatar(mood: mood, size: size, seed: StickerLibrary.daySeed(date, shuffle: shuffle),
                   useStickers: useStickers)
    }

    var message: String {
        let s = summary
        return GuiltCopy.line(
            mood: s.mood, task: s.focus ?? s.today.first, streak: s.streak, nickname: nickname,
            missedLastTime: s.focus?.missedLastTime(asOf: date) ?? false,
            seed: DayKey.make(date) + "\(s.mood.rawValue)")
    }
}

struct GuguProvider: TimelineProvider {
    func placeholder(in context: Context) -> GuguEntry {
        GuguEntry(date: Date(),
                  tasks: [HabitTask(name: "背单词", emoji: "📚", hour: 21, minute: 0, weekdays: HabitTask.allDays)],
                  nickname: "")
    }

    func getSnapshot(in context: Context, completion: @escaping (GuguEntry) -> Void) {
        completion(GuguEntry(date: Date(), tasks: TaskRepository.load(), nickname: TaskRepository.nickname()))
    }

    /// Mood depends on the clock, so pre-compute an entry every 15 minutes until
    /// midnight; WidgetKit swaps them in on its own without waking us up.
    func getTimeline(in context: Context, completion: @escaping (Timeline<GuguEntry>) -> Void) {
        let tasks = TaskRepository.load()
        let nickname = TaskRepository.nickname()
        let calendar = Calendar.current
        let now = Date()
        let midnight = calendar.date(byAdding: .day, value: 1, to: calendar.startOfDay(for: now))!

        var entries = [GuguEntry(date: now, tasks: tasks, nickname: nickname)]
        var t = calendar.nextDate(after: now, matching: DateComponents(second: 0), matchingPolicy: .nextTime)!
        // Align to the next quarter hour.
        let minute = calendar.component(.minute, from: t)
        t = calendar.date(byAdding: .minute, value: (15 - minute % 15) % 15, to: t)!
        while t < midnight {
            entries.append(GuguEntry(date: t, tasks: tasks, nickname: nickname))
            t = t.addingTimeInterval(15 * 60)
        }
        entries.append(GuguEntry(date: midnight, tasks: tasks, nickname: nickname))
        completion(Timeline(entries: entries, policy: .after(midnight.addingTimeInterval(60))))
    }
}

// MARK: - Views

struct GuguWidgetView: View {
    @Environment(\.widgetFamily) private var family
    let entry: GuguEntry

    var body: some View {
        let summary = entry.summary
        switch family {
        case .systemMedium:
            MediumView(entry: entry, summary: summary)
                .containerBackground(summary.mood.background.gradient, for: .widget)
        case .accessoryRectangular:
            RectangularView(entry: entry, summary: summary)
                .containerBackground(.clear, for: .widget)
        default:
            SmallView(entry: entry, summary: summary)
                .containerBackground(summary.mood.background.gradient, for: .widget)
        }
    }
}

private struct StreakBadge: View {
    let streak: Int
    var body: some View {
        HStack(spacing: 3) {
            Image(systemName: "flame.fill")
            Text("\(streak)").monospacedDigit()
        }
        .font(.system(size: 22, weight: .heavy, design: .rounded))
    }
}

private struct SmallView: View {
    let entry: GuguEntry
    let summary: DaySummary

    var body: some View {
        VStack(spacing: 2) {
            HStack(alignment: .top) {
                StreakBadge(streak: summary.streak)
                Spacer()
                if let focus = summary.focus { Text(focus.emoji).font(.title3) }
            }
            entry.avatar(summary.mood, size: 74)
                .frame(height: 70)
            Text(entry.message)
                .font(.system(size: 12, weight: .bold))
                .multilineTextAlignment(.center)
                .lineLimit(2)
                .minimumScaleFactor(0.8)
        }
        .foregroundStyle(summary.mood.foreground)
    }
}

private struct MediumView: View {
    let entry: GuguEntry
    let summary: DaySummary

    var body: some View {
        HStack(spacing: 12) {
            VStack(spacing: 4) {
                entry.avatar(summary.mood, size: 96)
                StreakBadge(streak: summary.streak)
            }
            .frame(width: 104)

            VStack(alignment: .leading, spacing: 6) {
                Text(entry.message)
                    .font(.system(size: 14, weight: .bold))
                    .lineLimit(2)
                    .minimumScaleFactor(0.8)
                    .fixedSize(horizontal: false, vertical: true)

                ForEach(summary.today.prefix(3)) { task in
                    let done = task.isDone(on: entry.date)
                    Button(intent: ToggleTaskIntent(taskID: task.id.uuidString)) {
                        HStack(spacing: 6) {
                            Image(systemName: done ? "checkmark.circle.fill" : "circle")
                                .font(.system(size: 16, weight: .semibold))
                            Text("\(task.emoji) \(task.name)")
                                .font(.system(size: 13, weight: .semibold))
                                .strikethrough(done)
                                .lineLimit(1)
                            Spacer(minLength: 0)
                            Text(task.timeText).font(.system(size: 11)).opacity(0.75)
                        }
                        .padding(.horizontal, 8).padding(.vertical, 5)
                        .background(.white.opacity(done ? 0.12 : 0.22), in: .capsule)
                    }
                    .buttonStyle(.plain)
                }
                if summary.today.isEmpty {
                    Text("今天没有安排").font(.caption).opacity(0.8)
                }
            }
        }
        .foregroundStyle(summary.mood.foreground)
    }
}

private struct RectangularView: View {
    let entry: GuguEntry
    let summary: DaySummary

    var body: some View {
        VStack(alignment: .leading, spacing: 1) {
            HStack(spacing: 4) {
                Image(systemName: "flame.fill")
                Text("\(summary.streak) 天 · Bibu \(summary.mood.label)").fontWeight(.semibold)
            }
            .font(.caption)
            Text(entry.message)
                .font(.caption2)
                .lineLimit(2)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

// MARK: - Widget

struct GuguWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "GuguWidget", provider: GuguProvider()) { entry in
            GuguWidgetView(entry: entry)
        }
        .configurationDisplayName("Bibu 监督")
        .description("Bibu 盯着你今天的任务，拖得越久它越崩溃。")
        .supportedFamilies([.systemSmall, .systemMedium, .accessoryRectangular])
    }
}

@main
struct GuguWidgetBundle: WidgetBundle {
    var body: some Widget { GuguWidget() }
}

#Preview(as: .systemMedium) {
    GuguWidget()
} timeline: {
    let task = HabitTask(name: "背单词", emoji: "📚", hour: 9, minute: 0, weekdays: HabitTask.allDays)
    GuguEntry(date: .now, tasks: [task], nickname: "小明")
}
