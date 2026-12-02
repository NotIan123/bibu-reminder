import SwiftUI

/// Gugu, a chubby pigeon drawn with plain shapes. `size` is the square it fits in.
struct MascotView: View {
    var mood: Mood
    var size: CGFloat = 160
    /// Bobbing/shaking. Widgets render a single frame, so they pass false.
    var animated: Bool = false

    @State private var phase = false

    private var s: CGFloat { size }
    private var bodyColor: Color { mood == .meltdown ? Color(hex: 0x9C9AB3) : Color(hex: 0x93A3C0) }
    private var wingColor: Color { mood == .meltdown ? Color(hex: 0x7F7C9A) : Color(hex: 0x7385A6) }
    private let belly = Color(hex: 0xD5DDEB)
    private let beak = Color(hex: 0xF5A23A)
    private let ink = Color(hex: 0x1F2433)

    var body: some View {
        ZStack {
            if mood == .bailed {
                backTurned
            } else {
                effectsBehind
                feet
                wings
                Ellipse().fill(bodyColor).frame(width: s * 0.74, height: s * 0.74).at(0.5, 0.53, s)
                tuft
                collar
                Ellipse().fill(belly).frame(width: s * 0.46, height: s * 0.3).at(0.5, 0.75, s)
                if mood == .happy || mood == .chill { cheeks }
                eyes
                beakView
                effectsFront
            }
        }
        .frame(width: s, height: s)
        .offset(y: animated && phase ? -s * bobAmount : 0)
        .rotationEffect(.degrees(animated && mood >= .panic ? (phase ? 3 : -3) : 0))
        .onAppear {
            guard animated else { return }
            withAnimation(.easeInOut(duration: mood >= .panic ? 0.18 : 1.1).repeatForever(autoreverses: true)) {
                phase = true
            }
        }
        .id(mood) // restart the animation when the mood changes
        .accessibilityLabel("Bibu 现在\(mood.label)")
    }

    /// "鸽了": Bibu has turned its back on you, under its own grey rain cloud.
    private var backTurned: some View {
        let back = Color(hex: 0xA9AEBF)
        let darker = Color(hex: 0x8C91A5)
        return ZStack {
            feet
            // Tail feathers poking out at the bottom.
            BeakShape().fill(darker).frame(width: s * 0.2, height: s * 0.16)
                .rotationEffect(.degrees(180)).at(0.5, 0.86, s)
            Ellipse().fill(back).frame(width: s * 0.74, height: s * 0.74).at(0.5, 0.53, s)
            // Folded wings seen from behind.
            Ellipse().fill(darker).frame(width: s * 0.24, height: s * 0.36)
                .rotationEffect(.degrees(12)).at(0.36, 0.64, s)
            Ellipse().fill(darker).frame(width: s * 0.24, height: s * 0.36)
                .rotationEffect(.degrees(-12)).at(0.64, 0.64, s)
            Capsule().fill(back).frame(width: s * 0.05, height: s * 0.12)
                .rotationEffect(.degrees(-15)).at(0.48, 0.17, s)
            // A sliver of neck sheen, the only colour left.
            Capsule()
                .fill(LinearGradient(colors: [Color(hex: 0x3FB8A4), Color(hex: 0x8D6BD1)],
                                     startPoint: .leading, endPoint: .trailing))
                .frame(width: s * 0.4, height: s * 0.05).opacity(0.45).at(0.5, 0.33, s)
            Image(systemName: "cloud.rain.fill")
                .font(.system(size: s * 0.24))
                .foregroundStyle(Color(hex: 0xB4B8C8), Color(hex: 0x8FD3FF))
                .at(0.72, 0.1, s)
        }
    }

    private var bobAmount: CGFloat {
        switch mood {
        case .happy: 0.05
        case .panic, .meltdown: 0.01
        default: 0.025
        }
    }

    // MARK: Parts

    private var feet: some View {
        HStack(spacing: s * 0.12) {
            ForEach(0..<2, id: \.self) { _ in
                Capsule().fill(beak).frame(width: s * 0.1, height: s * 0.05)
            }
        }
        .at(0.5, 0.905, s)
    }

    private var wings: some View {
        let flap: Double = mood >= .panic ? 35 : (mood == .happy ? 20 : 0)
        return ZStack {
            Ellipse().fill(wingColor).frame(width: s * 0.17, height: s * 0.32)
                .rotationEffect(.degrees(20 + flap), anchor: .top)
                .at(0.17, 0.6, s)
            Ellipse().fill(wingColor).frame(width: s * 0.17, height: s * 0.32)
                .rotationEffect(.degrees(-20 - flap), anchor: .top)
                .at(0.83, 0.6, s)
        }
    }

    private var tuft: some View {
        ZStack {
            Capsule().fill(bodyColor).frame(width: s * 0.05, height: s * 0.12)
                .rotationEffect(.degrees(-15)).at(0.48, 0.17, s)
            Capsule().fill(bodyColor).frame(width: s * 0.045, height: s * 0.09)
                .rotationEffect(.degrees(25)).at(0.54, 0.19, s)
        }
    }

    /// The green-purple sheen on a pigeon's neck.
    private var collar: some View {
        Capsule()
            .fill(LinearGradient(colors: [Color(hex: 0x3FB8A4), Color(hex: 0x8D6BD1), Color(hex: 0x3FB8A4)],
                                 startPoint: .leading, endPoint: .trailing))
            .frame(width: s * 0.56, height: s * 0.09)
            .opacity(mood == .meltdown ? 0.5 : 0.9)
            .at(0.5, 0.58, s)
    }

    private var cheeks: some View {
        ZStack {
            Circle().fill(Color(hex: 0xF28AA0, opacity: 0.6)).frame(width: s * 0.08).at(0.3, 0.47, s)
            Circle().fill(Color(hex: 0xF28AA0, opacity: 0.6)).frame(width: s * 0.08).at(0.7, 0.47, s)
        }
    }

    @ViewBuilder private var eyes: some View {
        ForEach([-1.0, 1.0], id: \.self) { side in
            eye(side: side).at(0.5 + side * 0.13, 0.38, s)
        }
        if mood == .worried || mood == .panic || mood == .nudge {
            brows
        }
    }

    @ViewBuilder private func eye(side: Double) -> some View {
        let w = s * 0.13
        switch mood {
        case .happy:
            HappyEye().stroke(ink, style: StrokeStyle(lineWidth: s * 0.025, lineCap: .round))
                .frame(width: w, height: w * 0.55)
        case .bailed:
            EmptyView() // drawn from behind; no face (see backTurned)
        case .chill:
            ZStack {
                Circle().fill(.white).frame(width: w)
                Circle().fill(ink).frame(width: w * 0.55)
                Circle().fill(.white).frame(width: w * 0.18).offset(x: w * 0.1, y: -w * 0.1)
            }
        case .nudge:
            // Unimpressed side-eye: half-closed lid, pupils sliding right.
            ZStack {
                Circle().fill(.white).frame(width: w)
                Circle().fill(ink).frame(width: w * 0.5).offset(x: w * 0.2, y: w * 0.08)
                Rectangle().fill(bodyColor).frame(width: w * 1.1, height: w * 0.5).offset(y: -w * 0.28)
                Rectangle().fill(ink).frame(width: w * 1.05, height: s * 0.014).offset(y: -w * 0.03)
            }
            .frame(width: w, height: w)
            .clipShape(Circle())
        case .worried:
            ZStack {
                Circle().fill(.white).frame(width: w * 1.05)
                Circle().fill(ink).frame(width: w * 0.5).offset(y: w * 0.08)
                Circle().fill(.white).frame(width: w * 0.16).offset(x: w * 0.08, y: -w * 0.02)
            }
        case .panic:
            ZStack {
                Circle().fill(.white).frame(width: w * 1.35)
                Circle().stroke(ink.opacity(0.25), lineWidth: s * 0.006).frame(width: w * 1.35)
                Circle().fill(ink).frame(width: w * 0.32)
            }
        case .meltdown:
            // Squeezed shut: > <
            SquintEye(flipped: side > 0)
                .stroke(ink, style: StrokeStyle(lineWidth: s * 0.025, lineCap: .round, lineJoin: .round))
                .frame(width: w * 0.9, height: w * 0.8)
        }
    }

    private var brows: some View {
        let tilt: Double = mood == .nudge ? 0 : 18
        return ZStack {
            Capsule().fill(ink).frame(width: s * 0.11, height: s * 0.022)
                .rotationEffect(.degrees(-tilt)).at(0.37, mood == .panic ? 0.25 : 0.28, s)
            Capsule().fill(ink).frame(width: s * 0.11, height: s * 0.022)
                .rotationEffect(.degrees(tilt)).at(0.63, mood == .panic ? 0.25 : 0.28, s)
        }
    }

    @ViewBuilder private var beakView: some View {
        let open = mood == .panic || mood == .meltdown
        ZStack {
            Ellipse().fill(.white.opacity(0.85)).frame(width: s * 0.07, height: s * 0.035).at(0.5, 0.435, s)
            BeakShape().fill(beak).frame(width: s * 0.1, height: s * 0.07).at(0.5, 0.48, s)
            if open {
                BeakShape().fill(Color(hex: 0xD9822B))
                    .frame(width: s * 0.08, height: s * 0.05)
                    .rotationEffect(.degrees(180))
                    .at(0.5, 0.54, s)
            }
        }
    }

    @ViewBuilder private var effectsBehind: some View {
        if mood == .happy {
            ForEach(Array([(0.12, 0.18, 0.09), (0.88, 0.24, 0.07), (0.84, 0.72, 0.06)].enumerated()), id: \.offset) { _, p in
                Image(systemName: "sparkle")
                    .font(.system(size: s * p.2, weight: .bold))
                    .foregroundStyle(.white.opacity(0.9))
                    .at(p.0, p.1, s)
            }
        }
    }

    @ViewBuilder private var effectsFront: some View {
        switch mood {
        case .worried:
            Drop().fill(Color(hex: 0x8FD3FF)).frame(width: s * 0.06, height: s * 0.09).at(0.78, 0.26, s)
        case .panic:
            ZStack {
                Drop().fill(Color(hex: 0x8FD3FF)).frame(width: s * 0.07, height: s * 0.1).at(0.8, 0.22, s)
                Drop().fill(Color(hex: 0x8FD3FF)).frame(width: s * 0.05, height: s * 0.075).at(0.2, 0.3, s)
                Drop().fill(Color(hex: 0x8FD3FF)).frame(width: s * 0.04, height: s * 0.06).at(0.36, 0.5, s)
            }
        case .meltdown:
            ZStack {
                // Tear streams
                Capsule().fill(Color(hex: 0x8FD3FF)).frame(width: s * 0.045, height: s * 0.3).at(0.37, 0.55, s)
                Capsule().fill(Color(hex: 0x8FD3FF)).frame(width: s * 0.045, height: s * 0.3).at(0.63, 0.55, s)
                // Personal rain cloud
                Image(systemName: "cloud.rain.fill")
                    .font(.system(size: s * 0.2))
                    .foregroundStyle(.white.opacity(0.9), Color(hex: 0x8FD3FF))
                    .at(0.82, 0.1, s)
            }
        default:
            EmptyView()
        }
    }
}

// MARK: - Small shapes

private struct HappyEye: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.maxY))
        p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.maxY), control: CGPoint(x: r.midX, y: r.minY - r.height * 0.6))
        return p
    }
}

private struct SquintEye: Shape {
    var flipped: Bool
    func path(in r: CGRect) -> Path {
        var p = Path()
        let tipX = flipped ? r.minX : r.maxX
        let backX = flipped ? r.maxX : r.minX
        p.move(to: CGPoint(x: backX, y: r.minY))
        p.addLine(to: CGPoint(x: tipX, y: r.midY))
        p.addLine(to: CGPoint(x: backX, y: r.maxY))
        return p
    }
}

private struct BeakShape: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.minY))
        p.addQuadCurve(to: CGPoint(x: r.midX, y: r.maxY), control: CGPoint(x: r.maxX * 0.85, y: r.maxY * 0.7))
        p.addQuadCurve(to: CGPoint(x: r.minX, y: r.minY), control: CGPoint(x: r.maxX * 0.15, y: r.maxY * 0.7))
        return p
    }
}

private struct Drop: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.midX, y: r.minY))
        p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.maxY - r.width / 2), control: CGPoint(x: r.maxX, y: r.midY * 0.8))
        p.addArc(center: CGPoint(x: r.midX, y: r.maxY - r.width / 2), radius: r.width / 2,
                 startAngle: .degrees(0), endAngle: .degrees(180), clockwise: false)
        p.addQuadCurve(to: CGPoint(x: r.midX, y: r.minY), control: CGPoint(x: r.minX, y: r.midY * 0.8))
        return p
    }
}

private extension View {
    /// Places the view's center at (x, y), given as fractions of the mascot square.
    func at(_ x: Double, _ y: Double, _ s: CGFloat) -> some View {
        offset(x: (x - 0.5) * s, y: (y - 0.5) * s)
    }
}

#Preview {
    LazyVGrid(columns: [GridItem(), GridItem(), GridItem()]) {
        ForEach(Mood.allCases) { m in
            MascotView(mood: m, size: 110).padding(6).background(m.background, in: .rect(cornerRadius: 20))
        }
    }
    .padding()
}
