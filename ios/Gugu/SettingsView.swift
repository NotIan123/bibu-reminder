import SwiftUI

struct SettingsView: View {
    @Environment(TaskStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var nickname = ""
    @State private var sentTest = false

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField("比如：小明", text: $nickname)
                } header: {
                    Text("Bibu 怎么叫你")
                } footer: {
                    Text("填了以后，Bibu 会点名，比如「认真的吗，\(nickname.isEmpty ? "你" : nickname)。」")
                }

                Section("试一下") {
                    Button(sentTest ? "5 秒后到，先回桌面" : "发一条测试通知") {
                        Task {
                            await NotificationScheduler.requestPermission()
                            await NotificationScheduler.sendTest(task: store.tasks.first, nickname: nickname)
                            sentTest = true
                        }
                    }
                }

                if StickerLibrary.isAvailable {
                    Section {
                        Toggle("用表情包代替 Bibu", isOn: Binding(
                            get: { store.useStickers },
                            set: { store.setUseStickers($0) }))
                    } footer: {
                        Text("每天按心情随机抽一张，共 \(StickerLibrary.index.values.map(\.count).reduce(0, +)) 张。首页右上角可以换一张。")
                    }
                }

                Section("七种状态") {
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible()), count: 3), spacing: 12) {
                        ForEach(Mood.allCases) { mood in
                            VStack(spacing: 4) {
                                MoodAvatar(mood: mood, size: 84,
                                           seed: StickerLibrary.daySeed(Date(), shuffle: store.stickerShuffle),
                                           useStickers: store.useStickers)
                                Text(mood.label).font(.caption.weight(.semibold))
                            }
                            .foregroundStyle(mood.foreground)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 8)
                            .background(mood.background, in: .rect(cornerRadius: 16))
                        }
                    }
                    .padding(.vertical, 4)
                }
            }
            .navigationTitle("设置")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("完成") {
                        store.setNickname(nickname.trimmingCharacters(in: .whitespaces))
                        dismiss()
                    }
                }
            }
            .onAppear { nickname = store.nickname }
        }
    }
}
