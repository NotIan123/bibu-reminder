import SwiftUI
import ImageIO
import UniformTypeIdentifiers
import UserNotifications

/// Mood-tagged stickers bundled in the app (see stickers/classify_moods.py).
/// The widget extension reads them straight out of the containing app's bundle.
enum StickerLibrary {
    static var bundleURL: URL {
        let main = Bundle.main.bundleURL
        // Gugu.app/PlugIns/GuguWidgetExtension.appex → Gugu.app
        return main.pathExtension == "appex"
            ? main.deletingLastPathComponent().deletingLastPathComponent()
            : main
    }

    static let index: [String: [String]] = {
        let url = bundleURL.appendingPathComponent("stickers.json")
        guard let data = try? Data(contentsOf: url) else { return [:] }
        return (try? JSONDecoder().decode([String: [String]].self, from: data)) ?? [:]
    }()

    static var isAvailable: Bool { !index.isEmpty }

    /// Same seed → same sticker, so the app, widget and notifications agree.
    static func url(for mood: Mood, seed: String) -> URL? {
        guard let files = index[mood.key], !files.isEmpty else { return nil }
        return bundleURL.appendingPathComponent(files[GuiltCopy.stableHash(mood.key + seed) % files.count])
    }

    /// Seed for the home-screen sticker: changes daily, or when the user taps "换一张".
    static func daySeed(_ date: Date, shuffle: Int) -> String { DayKey.make(date) + "#\(shuffle)" }

    /// Decodes only the first frame, downscaled — cheap enough for widgets.
    static func firstFrame(_ url: URL, maxPixel: Int = 300) -> UIImage? {
        guard let src = CGImageSourceCreateWithURL(url as CFURL, nil) else { return nil }
        let opts: [CFString: Any] = [
            kCGImageSourceCreateThumbnailFromImageAlways: true,
            kCGImageSourceThumbnailMaxPixelSize: maxPixel,
            kCGImageSourceCreateThumbnailWithTransform: true,
        ]
        guard let cg = CGImageSourceCreateThumbnailAtIndex(src, 0, opts as CFDictionary) else { return nil }
        return UIImage(cgImage: cg)
    }

    /// Notifications only accept PNG/JPEG/GIF, so write the first frame out as PNG.
    /// The system moves the file into its own store, so it's written to a temp copy first.
    static func notificationAttachment(for mood: Mood, seed: String) -> UNNotificationAttachment? {
        guard TaskRepository.useStickers(),
              let url = url(for: mood, seed: seed),
              let png = firstFrame(url, maxPixel: 400)?.pngData() else { return nil }
        let tmp = FileManager.default.temporaryDirectory.appendingPathComponent("gugu-\(UUID().uuidString).png")
        guard (try? png.write(to: tmp)) != nil else { return nil }
        return try? UNNotificationAttachment(identifier: "sticker", url: tmp,
                                             options: [UNNotificationAttachmentOptionsTypeHintKey: UTType.png.identifier])
    }
}

/// Shows today's sticker for the mood, or Gugu when stickers are off / missing.
struct MoodAvatar: View {
    var mood: Mood
    var size: CGFloat
    var seed: String
    var useStickers: Bool
    var animated = false

    var body: some View {
        if useStickers, let url = StickerLibrary.url(for: mood, seed: seed) {
            Group {
                if animated {
                    AnimatedSticker(url: url)
                } else if let image = StickerLibrary.firstFrame(url) {
                    Image(uiImage: image).resizable().scaledToFit()
                } else {
                    MascotView(mood: mood, size: size)
                }
            }
            .frame(width: size, height: size)
        } else {
            MascotView(mood: mood, size: size, animated: animated)
        }
    }
}

/// Plays an animated WebP/GIF with ImageIO's built-in animator.
struct AnimatedSticker: UIViewRepresentable {
    let url: URL

    func makeCoordinator() -> Coordinator { Coordinator() }

    func makeUIView(context: Context) -> UIImageView {
        let view = UIImageView()
        view.contentMode = .scaleAspectFit
        view.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
        view.setContentCompressionResistancePriority(.defaultLow, for: .vertical)
        context.coordinator.play(url, in: view)
        return view
    }

    func updateUIView(_ view: UIImageView, context: Context) {
        if context.coordinator.url != url { context.coordinator.play(url, in: view) }
    }

    static func dismantleUIView(_ view: UIImageView, coordinator: Coordinator) { coordinator.stop() }

    final class Coordinator {
        private(set) var url: URL?
        private var token: Token?
        final class Token { var cancelled = false }

        func play(_ url: URL, in view: UIImageView) {
            stop()
            self.url = url
            let token = Token()
            self.token = token
            CGAnimateImageAtURLWithBlock(url as CFURL, nil) { [weak view] _, image, stop in
                guard !token.cancelled, let view else { stop.pointee = true; return }
                view.image = UIImage(cgImage: image)
            }
        }

        func stop() { token?.cancelled = true }
    }
}
