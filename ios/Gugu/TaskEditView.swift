import SwiftUI

struct TaskEditView: View {
    @Environment(TaskStore.self) private var store
    @Environment(\.dismiss) private var dismiss

    @State var task: HabitTask
    let isNew: Bool

    private let dayNames = ["日", "一", "二", "三", "四", "五", "六"]

    private var time: Binding<Date> {
        Binding {
            Calendar.current.date(bySettingHour: task.hour, minute: task.minute, second: 0, of: Date()) ?? Date()
        } set: { date in
            let c = Calendar.current.dateComponents([.hour, .minute], from: date)
            task.hour = c.hour ?? 0
            task.minute = c.minute ?? 0
        }
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("要做什么") {
                    HStack {
                        TextField("✅", text: $task.emoji)
                            .frame(width: 44)
                            .font(.title2)
                            .multilineTextAlignment(.center)
                            .onChange(of: task.emoji) { _, v in
                                if v.count > 1 { task.emoji = String(v.suffix(1)) }
                            }
                        TextField("比如：背单词、跑步、喝水", text: $task.name)
                    }
                }

                Section {
                    DatePicker("提醒时间", selection: time, displayedComponents: .hourAndMinute)
                    HStack(spacing: 6) {
                        ForEach(1...7, id: \.self) { day in
                            let on = task.weekdays.contains(day)
                            Button {
                                if on { task.weekdays.remove(day) } else { task.weekdays.insert(day) }
                            } label: {
                                Text(dayNames[day - 1])
                                    .font(.subheadline.weight(.semibold))
                                    .frame(maxWidth: .infinity, minHeight: 36)
                                    .background(on ? Color.accentColor : Color.secondary.opacity(0.15),
                                                in: .circle)
                                    .foregroundStyle(on ? .white : .primary)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                } header: {
                    Text("什么时候")
                } footer: {
                    Text("到点后 Bibu 会提醒你。1 小时、3 小时后各追一次，23:00 再来最后一次。做完就不会再吵你。")
                }

                if !isNew {
                    Section {
                        Button("删除这个任务", role: .destructive) {
                            store.delete(task)
                            dismiss()
                        }
                    } footer: {
                        Text("已经连续 \(task.streak()) 天。Bibu 只是提一下。")
                    }
                }
            }
            .navigationTitle(isNew ? "新任务" : "编辑任务")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("取消") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("保存") {
                        task.name = task.name.trimmingCharacters(in: .whitespaces)
                        if task.emoji.isEmpty { task.emoji = "✅" }
                        store.upsert(task)
                        dismiss()
                    }
                    .disabled(task.name.trimmingCharacters(in: .whitespaces).isEmpty || task.weekdays.isEmpty)
                }
            }
        }
    }
}
