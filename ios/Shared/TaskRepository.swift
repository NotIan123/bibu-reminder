import Foundation
import Observation
import WidgetKit

enum SharedConfig {
    /// Shared between the app and the widget so both see the same tasks.
    /// Derived from the bundle ID (set in Config/Signing.xcconfig) so it always matches
    /// the entitlements: app `X.gugu` and widget `X.gugu.widget` → `group.X.gugu`.
    static let appGroup: String = {
        var id = Bundle.main.bundleIdentifier ?? "com.example.gugu"
        if id.hasSuffix(".widget") { id.removeLast(".widget".count) }
        return "group." + id
    }()
}

/// Plain load/save on the App Group defaults. Used by the app, the widget and the intent.
enum TaskRepository {
    private static let tasksKey = "tasks.v1"
    private static let nicknameKey = "nickname"

    static var defaults: UserDefaults { UserDefaults(suiteName: SharedConfig.appGroup) ?? .standard }

    static func load() -> [HabitTask] {
        guard let data = defaults.data(forKey: tasksKey) else { return seed() }
        return (try? JSONDecoder().decode([HabitTask].self, from: data)) ?? []
    }

    static func save(_ tasks: [HabitTask]) {
        if let data = try? JSONEncoder().encode(tasks) { defaults.set(data, forKey: tasksKey) }
        WidgetCenter.shared.reloadAllTimelines()
    }

    static func nickname() -> String { defaults.string(forKey: nicknameKey) ?? "" }

    static func setNickname(_ name: String) {
        defaults.set(name, forKey: nicknameKey)
        WidgetCenter.shared.reloadAllTimelines()
    }

    /// Stickers replace Gugu unless the user switched them off.
    static func useStickers() -> Bool {
        StickerLibrary.isAvailable && (defaults.object(forKey: "useStickers") as? Bool ?? true)
    }

    static func setUseStickers(_ on: Bool) {
        defaults.set(on, forKey: "useStickers")
        WidgetCenter.shared.reloadAllTimelines()
    }

    /// Bumped by "换一张" so the app and widget move to the next sticker together.
    static func stickerShuffle() -> Int { defaults.integer(forKey: "stickerShuffle") }

    static func bumpStickerShuffle() {
        defaults.set(stickerShuffle() + 1, forKey: "stickerShuffle")
        WidgetCenter.shared.reloadAllTimelines()
    }

    /// First launch: one example so the widget isn't empty. Delete it anytime.
    private static func seed() -> [HabitTask] {
        let example = HabitTask(name: "背单词", emoji: "📚", hour: 21, minute: 0, weekdays: HabitTask.allDays)
        save([example])
        return [example]
    }
}

/// Observable wrapper the SwiftUI app binds to.
@Observable
final class TaskStore {
    var tasks: [HabitTask] = []
    var nickname: String = ""
    var useStickers = true
    var stickerShuffle = 0

    init() { reload() }

    /// Pick up changes the widget made while the app was in the background.
    func reload() {
        tasks = TaskRepository.load()
        nickname = TaskRepository.nickname()
        useStickers = TaskRepository.useStickers()
        stickerShuffle = TaskRepository.stickerShuffle()
    }

    func setUseStickers(_ on: Bool) {
        TaskRepository.setUseStickers(on)
        useStickers = TaskRepository.useStickers()
        reschedule() // notification pictures follow the setting
    }

    func shuffleSticker() {
        TaskRepository.bumpStickerShuffle()
        stickerShuffle = TaskRepository.stickerShuffle()
    }

    func upsert(_ task: HabitTask) {
        if let i = tasks.firstIndex(where: { $0.id == task.id }) { tasks[i] = task } else { tasks.append(task) }
        persist()
    }

    func delete(_ task: HabitTask) {
        tasks.removeAll { $0.id == task.id }
        persist()
    }

    func toggle(_ task: HabitTask, on date: Date = Date()) {
        guard let i = tasks.firstIndex(where: { $0.id == task.id }) else { return }
        tasks[i].toggle(on: date)
        persist()
    }

    func setNickname(_ name: String) {
        nickname = name
        TaskRepository.setNickname(name)
        reschedule()
    }

    func reschedule() {
        let tasks = tasks, nickname = nickname
        Task { await NotificationScheduler.reschedule(tasks: tasks, nickname: nickname) }
    }

    private func persist() {
        TaskRepository.save(tasks)
        reschedule()
    }
}
