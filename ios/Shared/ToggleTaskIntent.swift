import AppIntents
import WidgetKit

/// Tapping the check button on the widget runs this without opening the app.
struct ToggleTaskIntent: AppIntent {
    static var title: LocalizedStringResource = "完成任务"
    static var description = IntentDescription("把今天的任务标记为完成（或取消）。")

    @Parameter(title: "任务 ID")
    var taskID: String

    init() {}
    init(taskID: String) { self.taskID = taskID }

    func perform() async throws -> some IntentResult {
        var tasks = TaskRepository.load()
        guard let i = tasks.firstIndex(where: { $0.id.uuidString == taskID }) else { return .result() }
        tasks[i].toggle(on: Date())
        TaskRepository.save(tasks)
        await NotificationScheduler.reschedule(tasks: tasks, nickname: TaskRepository.nickname())
        WidgetCenter.shared.reloadAllTimelines()
        return .result()
    }
}
