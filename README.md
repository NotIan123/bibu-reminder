# Bibu 监督

一个会"情感绑架"你的每日提醒 app，有 iOS 和 Android 两个版本。你设定每天要做的事，到点没做，Bibu 就开始阴阳怪气；拖得越久，它越崩溃。

## 📱 Android 直接下载

**用 Android 手机打开 → [notian123.github.io/bibu-reminder](https://notian123.github.io/bibu-reminder/) → 点"下载"。**

或者直接下载安装包：[Bibu.apk](https://github.com/NotIan123/bibu-reminder/releases/latest/download/Bibu.apk)（Android 9 及以上）。手机问能不能"安装未知应用"时选允许。

iPhone 暂时只能自己用 Xcode 编译安装（见下文）。

<img src="docs/screenshot.png" width="260" alt="Bibu 监督首页">

---

- **任务自己设**：名字、emoji、提醒时间、每周哪几天。每个任务单独算连续天数。
- **七种心情**：满意 → 等着 → 盯着你（到点）→ 担心（过 1 小时）→ 慌了（过 3 小时或晚上 10 点后）→ 崩溃（23 点后），以及鸽了之后的「鸽了」。
- **逐级提醒**：到点、1 小时后、3 小时后、23:00 各一次，做完就不再提醒。
- **桌面小组件**：可以直接在小组件上打勾。Android 版可以随意拉伸，布局会跟着变。
- **补救规则**：连续鸽 1–2 天，做回来就接上；连续鸽满 3 天才断掉。断掉后第二天进入「鸽了」状态。
- **连续记录日历**：浅橙色带子一直连到今天，补回来的日子冻在冰块里，断掉的日子打红叉，以前的纪录变灰。
- **表情包**：按心情每天随机抽一张（见下文，仓库里不含表情包）。

```
ios/       SwiftUI app + WidgetKit 小组件（iOS 17+）
android/   Kotlin + Jetpack Compose app + Glance 小组件（Android 9+）
tools/     下载 GIPHY 表情包、按心情分类的脚本
```

## iOS

1. 复制 `ios/Config/Local.xcconfig.example` 为 `ios/Config/Local.xcconfig`，填入你的 Apple 开发者 Team ID 和 bundle ID 前缀。这个文件不会被提交。
2. 用 Xcode 打开 `ios/Gugu.xcodeproj`，选模拟器或你的 iPhone 运行。

免费的 Personal Team 也能用，但装到真机上的 app 7 天后需要重装。

## Android

```bash
cd android
./gradlew assembleRelease
```

需要 JDK 17 和 Android SDK。在 `android/local.properties` 写上 `sdk.dir=…`，或者设置 `ANDROID_HOME`。
APK 输出在 `android/app/build/outputs/apk/release/`，用的是 debug 签名，适合自己装，不能上架。

## 表情包（不在仓库里）

app 里用的表情包是其他画师的作品，所以**没有放进仓库**。没有表情包时，iOS 版显示自带的鸽子形象，Android 版只显示文字。

想加表情包：

1. 去 [developers.giphy.com](https://developers.giphy.com/) 申请一个 API key，存进 `~/.config/giphy/key`。
2. 下载某个 GIPHY 创作者的全部表情包，再按标题关键词分到六种心情里：

```bash
cd tools
python3 giphy_download.py <GIPHY用户名> --list   # 先看有多少张
python3 giphy_download.py <GIPHY用户名>
python3 classify_moods.py <GIPHY用户名>          # 复制进 iOS 和 Android 两个 app
```

分类规则在 `classify_moods.py` 顶部，按需要调整关键词。标题看不出情绪的表情包，可以用本地小工具手动分类：

```bash
python3 label_server.py <GIPHY用户名>                 # 给没分到类的表情包选情绪
python3 label_server.py <GIPHY用户名> --pick bailed   # 挑「鸽了」用的表情包
# 然后用浏览器打开 http://127.0.0.1:8765，选完再跑一次 classify_moods.py
```

分类结果存在下载文件夹里，不会进 git。请只把下载的表情包留给自己用，并遵守 GIPHY 的条款和原作者的授权。
