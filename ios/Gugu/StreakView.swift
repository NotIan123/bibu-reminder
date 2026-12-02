import SwiftUI

/// Streak calendar for one task: the number, Bibu's mood, a month of days with the
/// streak drawn as a continuous band, and the next goal.
struct StreakView: View {
    @Environment(TaskStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State var taskID: UUID
    @State private var month = Date()

    private let now = Date()
    private var calendar: Calendar { .current }

    var body: some View {
        let task = store.tasks.first { $0.id == taskID } ?? store.tasks.first
        NavigationStack {
            ScrollView {
                if let task {
                    let history = StreakHistory(task: task, now: now)
                    let status = task.streakStatus(asOf: now)
                    VStack(spacing: 14) {
                        if store.tasks.count > 1 { taskPicker }
                        HeaderCard(task: task, status: status, mood: task.mood(at: now) ?? .chill,
                                   useStickers: store.useStickers, shuffle: store.stickerShuffle, now: now)
                        monthHeader
                        HStack(spacing: 10) {
                            StatTile(value: history.count(.done, inMonthOf: month), label: "本月完成",
                                     symbol: "checkmark", tint: Mood.happy.background)
                            StatTile(value: history.count(.repaired, inMonthOf: month), label: "冰冻保住",
                                     symbol: "snowflake", tint: Color(hex: 0x5BB6E3))
                            StatTile(value: history.best, label: "最长纪录",
                                     symbol: "trophy.fill", tint: Mood.nudge.background)
                        }
                        CalendarCard(history: history, month: month, now: now)
                        GoalCard(streak: status.streak)
                    }
                    .padding(.horizontal, 16)
                    .padding(.bottom, 28)
                }
            }
            .background(Color(.systemGroupedBackground))
            .navigationTitle("连续记录")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) { Button("完成") { dismiss() } }
            }
        }
    }

    private var taskPicker: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(store.tasks) { t in
                    let on = t.id == taskID
                    Button { withAnimation(.snappy) { taskID = t.id } } label: {
                        Text("\(t.emoji) \(t.name)")
                            .font(.subheadline.weight(.semibold))
                            .padding(.horizontal, 14).padding(.vertical, 8)
                            .background(on ? Color.primary : Color(.secondarySystemGroupedBackground), in: .capsule)
                            .foregroundStyle(on ? Color(.systemBackground) : .primary)
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.top, 4)
        }
    }

    private var monthHeader: some View {
        let start = calendar.date(from: calendar.dateComponents([.year, .month], from: month))!
        let canGoBack = start > calendar.date(from: calendar.dateComponents([.year, .month], from: store.tasks.first { $0.id == taskID }?.createdAt ?? now))!
        let canGoForward = start < calendar.date(from: calendar.dateComponents([.year, .month], from: now))!
        return HStack {
            Text(start, format: .dateTime.year().month(.wide))
                .font(.title3.weight(.bold))
            Spacer()
            HStack(spacing: 4) {
                MonthButton(symbol: "chevron.left", enabled: canGoBack) { shift(-1) }
                MonthButton(symbol: "chevron.right", enabled: canGoForward) { shift(1) }
            }
        }
        .padding(.top, 6)
        .padding(.horizontal, 4)
    }

    private func shift(_ months: Int) {
        withAnimation(.snappy) { month = calendar.date(byAdding: .month, value: months, to: month)! }
    }
}

// MARK: - Header

/// The flame number. Warm gradient, same orange the 🔥 badges use elsewhere.
private let streakGradient = LinearGradient(colors: [Color(hex: 0xF4C542), Color(hex: 0xF2903F), Color(hex: 0xE5534B)],
                                            startPoint: .topLeading, endPoint: .bottomTrailing)

private struct HeaderCard: View {
    let task: HabitTask
    let status: StreakStatus
    let mood: Mood
    let useStickers: Bool
    let shuffle: Int
    let now: Date

    var body: some View {
        HStack(alignment: .center, spacing: 8) {
            VStack(alignment: .leading, spacing: 2) {
                Text("\(task.emoji) \(task.name)")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(.secondary)
                Text("\(status.streak)")
                    .font(.system(size: 76, weight: .black, design: .rounded))
                    .foregroundStyle(streakGradient)
                    .contentTransition(.numericText())
                    .padding(.top, -4)
                Text(status.streak > 0 ? "天连续" : "还没开始连续")
                    .font(.title3.weight(.heavy))
                    .foregroundStyle(Color(hex: 0xF2903F))
                Text(statusLine)
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                    .padding(.top, 6)
            }
            Spacer(minLength: 0)
            MoodAvatar(mood: mood, size: 128, seed: StickerLibrary.daySeed(now, shuffle: shuffle),
                       useStickers: useStickers, animated: true)
                .padding(10)
                .background(mood.background.opacity(0.16), in: .circle)
        }
        .padding(20)
        .background(Color(.secondarySystemGroupedBackground), in: .rect(cornerRadius: 28))
    }

    private var statusLine: String {
        if task.isDone(on: now) { return "今天已完成，Bibu 满意。" }
        if status.isBroken { return status.lost > 1 ? "上一段 \(status.lost) 天断掉了。今天重新开始。" : "今天重新开始。" }
        if status.hasMissed { return "鸽了 \(status.missesInARow) 天，还剩 \(status.daysLeft) 天可以补救。" }
        if !task.isScheduled(on: now) { return "今天休息。" }
        return "今天还没做，\(task.timeText) 到点。"
    }
}

private struct MonthButton: View {
    let symbol: String
    let enabled: Bool
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            Image(systemName: symbol)
                .font(.subheadline.weight(.bold))
                .frame(width: 36, height: 36)
                .background(Color(.secondarySystemGroupedBackground), in: .circle)
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        .opacity(enabled ? 1 : 0.3)
    }
}

private struct StatTile: View {
    let value: Int
    let label: String
    let symbol: String
    let tint: Color
    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Image(systemName: symbol)
                .font(.caption.weight(.bold))
                .foregroundStyle(.white)
                .frame(width: 24, height: 24)
                .background(tint, in: .circle)
            Text("\(value)")
                .font(.system(.title2, design: .rounded).weight(.bold))
                .contentTransition(.numericText())
            Text(label)
                .font(.caption)
                .foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(14)
        .background(Color(.secondarySystemGroupedBackground), in: .rect(cornerRadius: 20))
    }
}

// MARK: - Calendar

/// Calendar palette: live streak in light orange with today in deep orange, grace days
/// frozen in ice, breaking days crossed in red, and old streaks greyed out.
private enum Cal {
    static let deep = Color(hex: 0xF2903F)
    static let liveBand = Color(hex: 0xFDE3CC)
    static let liveText = Color(hex: 0xD9721F)
    static let oldBand = Color(hex: 0xE9E9EE)
    static let oldText = Color(hex: 0x5E5E63)
    static let iceTop = Color(hex: 0xEAF7FF)
    static let iceBottom = Color(hex: 0xBFE6FA)
    static let iceEdge = Color(hex: 0x8ACDEE)
    static let cross = Color(hex: 0xE5534B)
}

private struct CalendarCard: View {
    let history: StreakHistory
    let month: Date
    let now: Date

    private var calendar: Calendar { .current }
    private let columns = Array(repeating: GridItem(.flexible(), spacing: 0), count: 7)

    var body: some View {
        let grid = history.monthGrid(containing: month)
        VStack(spacing: 10) {
            HStack(spacing: 0) {
                ForEach(weekdaySymbols, id: \.self) { s in
                    Text(s).font(.caption.weight(.semibold)).foregroundStyle(.secondary)
                        .frame(maxWidth: .infinity)
                }
            }
            LazyVGrid(columns: columns, spacing: 8) {
                ForEach(Array(grid.enumerated()), id: \.offset) { index, day in
                    if let day {
                        DayCell(day: day, mark: history.mark(for: day),
                                band: caps(day: day, column: index % 7) { history.inBand($0) },
                                ice: history.isIce(day) ? caps(day: day, column: index % 7) { history.isIce($0) } : nil,
                                live: history.inCurrentRun(day),
                                isToday: calendar.isDate(day, inSameDayAs: now))
                    } else {
                        Color.clear.frame(height: 40)
                    }
                }
            }
            legend
        }
        .padding(16)
        .background(Color(.secondarySystemGroupedBackground), in: .rect(cornerRadius: 28))
    }

    /// Rounded ends where a run (band or ice) starts/stops, including at the edges of each week row.
    private func caps(day: Date, column: Int, _ inRun: (Date) -> Bool) -> Caps? {
        guard inRun(day) else { return nil }
        let prev = calendar.date(byAdding: .day, value: -1, to: day)!
        let next = calendar.date(byAdding: .day, value: 1, to: day)!
        return Caps(left: column == 0 || !calendar.isDate(prev, equalTo: day, toGranularity: .month) || !inRun(prev),
                    right: column == 6 || !calendar.isDate(next, equalTo: day, toGranularity: .month) || !inRun(next))
    }

    private var weekdaySymbols: [String] {
        let s = calendar.veryShortStandaloneWeekdaySymbols // 日 一 二 …
        let shift = calendar.firstWeekday - 1
        return Array(s[shift...] + s[..<shift])
    }

    private var legend: some View {
        HStack(spacing: 12) {
            LegendSwatch(text: "连续中") { Capsule().fill(Cal.liveBand) }
            LegendSwatch(text: "今天") { Circle().fill(Cal.deep).frame(width: 10) }
            LegendSwatch(text: "冰冻") { IceCube().frame(width: 15, height: 15) }
            LegendSwatch(text: "断掉") { BrushCross().frame(width: 12, height: 12) }
            LegendSwatch(text: "以前") { Capsule().fill(Cal.oldBand) }
        }
        .padding(.top, 4)
    }
}

private struct Caps: Equatable {
    var left: Bool
    var right: Bool

    func shape(_ r: CGFloat) -> UnevenRoundedRectangle {
        UnevenRoundedRectangle(topLeadingRadius: left ? r : 0, bottomLeadingRadius: left ? r : 0,
                               bottomTrailingRadius: right ? r : 0, topTrailingRadius: right ? r : 0)
    }
}

private struct DayCell: View {
    let day: Date
    let mark: DayMark
    let band: Caps?
    let ice: Caps?
    let live: Bool
    let isToday: Bool

    var body: some View {
        let number = Calendar.current.component(.day, from: day)
        ZStack {
            if let band {
                band.shape(20).fill(live ? Cal.liveBand : Cal.oldBand)
                    .padding(.leading, band.left ? 3 : 0)
                    .padding(.trailing, band.right ? 3 : 0)
            }
            if ice != nil {
                // Back half of the ice; the date is drawn next, then the frosted front on top of it.
                IceCube(dashed: mark == .atRisk, part: .back).frame(width: 40, height: 40).offset(y: -5)
            }
            if isToday {
                if live && mark != .today {
                    Circle().fill(Cal.deep).frame(width: 36, height: 36)       // done today
                } else {
                    Circle().strokeBorder(live ? Cal.deep : Color.primary, lineWidth: 2.5).frame(width: 36, height: 36)
                }
            }
            Text("\(number)")
                .font(.system(.callout, design: .rounded).weight(weight))
                .foregroundStyle(textColor)
            if ice != nil {
                // Frosted front of the cube over the date: same number as its neighbours, sealed in ice.
                IceCube(dashed: mark == .atRisk, part: .front).frame(width: 40, height: 40).offset(y: -5)
            }
            if mark == .broke {
                BrushCross(color: Cal.cross.opacity(0.88)).frame(width: 26, height: 26)
            }
            if mark == .missed {
                Circle().fill(Color.secondary.opacity(0.5)).frame(width: 4, height: 4).offset(y: 13)
            }
        }
        .frame(height: 40)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(day, format: .dateTime.month().day()) + Text(" " + markLabel))
    }

    private var weight: Font.Weight {
        switch mark {
        case .done, .today: .bold
        case .repaired, .atRisk: .bold // same as its done neighbours
        case .broke: .semibold
        default: .regular
        }
    }

    private var textColor: Color {
        if isToday && live && mark != .today { return .white }
        switch mark {
        case .repaired, .atRisk: return live ? Cal.liveText : Cal.oldText // same colour as the band it sits in
        case .broke, .missed: return .secondary
        case .today: return .primary
        case .done: return band == nil ? .primary : (live ? Cal.liveText : Cal.oldText)
        case .off: return band == nil ? Color(.tertiaryLabel) : (live ? Cal.liveText.opacity(0.5) : Cal.oldText.opacity(0.45))
        case .future, .beforeStart: return Color(.tertiaryLabel)
        }
    }

    private var markLabel: String {
        switch mark {
        case .done: "完成"
        case .repaired: "鸽了，冰冻保住了连续"
        case .atRisk: "鸽了，还能补救"
        case .missed: "没做"
        case .broke: "没做，连续断了"
        case .today: "今天，还没做"
        case .off: "休息日"
        case .future, .beforeStart: ""
        }
    }
}

private struct CrossMark: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.minY)); p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
        p.move(to: CGPoint(x: r.maxX, y: r.minY)); p.addLine(to: CGPoint(x: r.minX, y: r.maxY))
        return p
    }
}

private struct LegendSwatch<S: View>: View {
    let text: String
    @ViewBuilder let swatch: () -> S
    var body: some View {
        HStack(spacing: 4) {
            swatch().frame(width: 16, height: 10)
            Text(text).font(.caption2).foregroundStyle(.secondary)
        }
    }
}

// MARK: - Goal

private struct GoalCard: View {
    let streak: Int

    var body: some View {
        let goal = StreakGoals.next(after: streak)
        let previous = StreakGoals.previous(before: goal)
        let progress = Double(streak - previous) / Double(max(1, goal - previous))
        VStack(alignment: .leading, spacing: 14) {
            HStack(alignment: .firstTextBaseline) {
                Text("下一个目标").font(.headline)
                Spacer()
                Text("再 \(goal - streak) 天到 \(goal) 天")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(Color(hex: 0xF2903F))
            }
            GeometryReader { geo in
                ZStack(alignment: .leading) {
                    Capsule().fill(Color(.tertiarySystemFill))
                    Capsule().fill(streakGradient)
                        .frame(width: max(14, geo.size.width * progress))
                }
            }
            .frame(height: 14)
            HStack(spacing: 0) {
                ForEach(StreakGoals.milestones.prefix(6), id: \.self) { m in
                    let reached = streak >= m
                    VStack(spacing: 3) {
                        Image(systemName: reached ? "flame.fill" : "flame")
                            .font(.system(size: 15, weight: .semibold))
                            .foregroundStyle(reached ? AnyShapeStyle(streakGradient) : AnyShapeStyle(Color(.tertiaryLabel)))
                        Text("\(m)")
                            .font(.system(.caption, design: .rounded).weight(.bold))
                            .foregroundStyle(reached ? .primary : .tertiary)
                    }
                    .frame(maxWidth: .infinity)
                    .opacity(m == goal ? 1 : (reached ? 1 : 0.7))
                    .scaleEffect(m == goal ? 1.12 : 1)
                }
            }
        }
        .padding(18)
        .background(Color(.secondarySystemGroupedBackground), in: .rect(cornerRadius: 24))
    }
}
