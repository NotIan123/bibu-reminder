import SwiftUI

struct ContentView: View {
    @Environment(TaskStore.self) private var store
    @State private var now = Date()
    @State private var editing: HabitTask?
    @State private var creating = false
    @State private var showingSettings = false

    private let ticker = Timer.publish(every: 30, on: .main, in: .common).autoconnect()

    var body: some View {
        let summary = DaySummary.make(tasks: store.tasks, now: now)
        let otherDays = store.tasks.filter { !$0.isScheduled(on: now) }

        NavigationStack {
            List {
                Section {
                    HeroCard(summary: summary, nickname: store.nickname, now: now,
                             useStickers: store.useStickers, shuffle: store.stickerShuffle,
                             onShuffle: store.shuffleSticker)
                        .listRowInsets(EdgeInsets())
                        .listRowBackground(Color.clear)
                }

                Section("今天 · \(summary.doneCount)/\(summary.today.count)") {
                    if summary.today.isEmpty {
                        Text("今天没有安排").foregroundStyle(.secondary)
                    }
                    ForEach(summary.today) { task in
                        TaskRow(task: task, now: now, isToday: true) { store.toggle(task) }
                            .contentShape(Rectangle())
                            .onTapGesture { editing = task }
                    }
                    .onDelete { offsets in offsets.map { summary.today[$0] }.forEach(store.delete) }
                }

                if !otherDays.isEmpty {
                    Section("其他日子") {
                        ForEach(otherDays) { task in
                            TaskRow(task: task, now: now, isToday: false) {}
                                .contentShape(Rectangle())
                                .onTapGesture { editing = task }
                        }
                        .onDelete { offsets in offsets.map { otherDays[$0] }.forEach(store.delete) }
                    }
                }
            }
            .navigationTitle("Bibu 监督")
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button { showingSettings = true } label: { Image(systemName: "gearshape") }
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button { creating = true } label: { Image(systemName: "plus") }
                }
            }
            .sheet(item: $editing) { task in
                TaskEditView(task: task, isNew: false)
            }
            .sheet(isPresented: $creating) {
                TaskEditView(task: HabitTask(name: "", emoji: "✅", hour: 20, minute: 0, weekdays: HabitTask.allDays),
                             isNew: true)
            }
            .sheet(isPresented: $showingSettings) { SettingsView() }
        }
        .onReceive(ticker) { now = $0 }
    }
}

private struct HeroCard: View {
    let summary: DaySummary
    let nickname: String
    let now: Date
    let useStickers: Bool
    let shuffle: Int
    let onShuffle: () -> Void

    var body: some View {
        let mood = summary.mood
        let message = GuiltCopy.line(
            mood: mood, task: summary.focus ?? summary.today.first, streak: summary.streak,
            nickname: nickname, missedLastTime: summary.focus?.missedLastTime(asOf: now) ?? false,
            seed: DayKey.make(now) + "\(mood.rawValue)")

        VStack(spacing: 10) {
            MoodAvatar(mood: mood, size: 170, seed: StickerLibrary.daySeed(now, shuffle: shuffle),
                       useStickers: useStickers, animated: true)
                .padding(.top, 14)
                .overlay(alignment: .topTrailing) {
                    if useStickers {
                        Button(action: onShuffle) {
                            Image(systemName: "shuffle")
                                .font(.footnote.weight(.bold))
                                .padding(8)
                                .background(.white.opacity(0.25), in: .circle)
                        }
                        .accessibilityLabel("换一张")
                        .offset(x: 70, y: 6)
                    }
                }
            Text(message)
                .font(.title3.weight(.bold))
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.horizontal, 20)
            HStack(spacing: 14) {
                Label("\(summary.streak) 天", systemImage: "flame.fill")
                Text("·")
                Text("Bibu \(mood.label)")
            }
            .font(.subheadline.weight(.semibold))
            .opacity(0.85)
            .padding(.bottom, 18)
        }
        .foregroundStyle(mood.foreground)
        .frame(maxWidth: .infinity)
        .background(mood.background.gradient, in: .rect(cornerRadius: 28))
        .animation(.spring, value: mood)
    }
}

private struct TaskRow: View {
    let task: HabitTask
    let now: Date
    let isToday: Bool
    let onToggle: () -> Void

    var body: some View {
        let done = task.isDone(on: now)
        let mood = task.mood(at: now)
        HStack(spacing: 12) {
            Text(task.emoji).font(.title2)
            VStack(alignment: .leading, spacing: 2) {
                Text(task.name).font(.body.weight(.medium))
                    .strikethrough(done, color: .secondary)
                HStack(spacing: 6) {
                    Text("\(task.timeText) · \(task.weekdayText)")
                    if let mood, mood > .chill {
                        Text(mood.label)
                            .padding(.horizontal, 6).padding(.vertical, 1)
                            .background(mood.background.opacity(0.2), in: .capsule)
                            .foregroundStyle(mood.background)
                    }
                }
                .font(.caption).foregroundStyle(.secondary)
            }
            Spacer()
            Label("\(task.streak(asOf: now))", systemImage: "flame.fill")
                .font(.subheadline.monospacedDigit())
                .foregroundStyle(.orange)
            if isToday {
                Button(action: onToggle) {
                    Image(systemName: done ? "checkmark.circle.fill" : "circle")
                        .font(.title2)
                        .foregroundStyle(done ? Color.green : Color.secondary)
                }
                .buttonStyle(.plain)
                .sensoryFeedback(.success, trigger: done)
            }
        }
        .padding(.vertical, 4)
    }
}

#Preview {
    ContentView().environment(TaskStore())
}
