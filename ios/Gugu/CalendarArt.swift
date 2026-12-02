import SwiftUI

/// A small translucent ice cube, drawn in a 0…1 box. Used for days the streak survived
/// a skip ("frozen"). Cold cyan faces, white glints, a snow cap and a faint cold glow.
///
/// To freeze something *inside* it, draw `.back`, then the content, then `.front`:
/// the front layer is a translucent frosted face plus glints, outline and snow.
struct IceCube: View {
    enum Part { case whole, back, front }
    var dashed = false // still repairable: the ice hasn't fully set yet
    var part: Part = .whole

    var body: some View {
        Canvas { ctx, size in
            let w = size.width, h = size.height
            func p(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: x * w, y: y * h) }
            func face(_ pts: [CGPoint]) -> Path {
                var path = Path(); path.addLines(pts); path.closeSubpath(); return path
            }
            let top = face([p(0.10, 0.30), p(0.50, 0.11), p(0.91, 0.26), p(0.52, 0.45)])
            let left = face([p(0.10, 0.30), p(0.52, 0.45), p(0.52, 0.93), p(0.12, 0.79)])
            let right = face([p(0.52, 0.45), p(0.91, 0.26), p(0.89, 0.73), p(0.52, 0.93)])
            var outline = Path()
            outline.addLines([p(0.10, 0.30), p(0.50, 0.11), p(0.91, 0.26), p(0.89, 0.73), p(0.52, 0.93), p(0.12, 0.79)])
            outline.closeSubpath()

            let drawBack = part != .front, drawFront = part != .back

            if drawBack {
            // Cold glow behind the cube.
            ctx.drawLayer { g in
                g.addFilter(.blur(radius: w * 0.08))
                g.fill(outline, with: .color(Color(hex: 0x7FD8FF).opacity(0.55)))
            }
            ctx.fill(left, with: .linearGradient(Gradient(colors: [Color(hex: 0xD6F3FF), Color(hex: 0xA9E3FB)]),
                                                 startPoint: p(0.1, 0.3), endPoint: p(0.5, 0.9)))
            ctx.fill(right, with: .linearGradient(Gradient(colors: [Color(hex: 0xB4E6FB), Color(hex: 0x86D0F2)]),
                                                  startPoint: p(0.5, 0.4), endPoint: p(0.9, 0.8)))
            ctx.fill(top, with: .linearGradient(Gradient(colors: [Color(hex: 0xF4FCFF), Color(hex: 0xD9F2FF)]),
                                                startPoint: p(0.3, 0.15), endPoint: p(0.7, 0.45)))
            // Back edges seen through the ice — this is what makes it read as transparent.
            var back = Path()
            back.move(to: p(0.50, 0.11)); back.addLine(to: p(0.50, 0.58))
            back.move(to: p(0.12, 0.79)); back.addLine(to: p(0.50, 0.58)); back.addLine(to: p(0.89, 0.73))
            ctx.stroke(back, with: .color(Color(hex: 0x5BB8E6).opacity(0.35)), style: StrokeStyle(lineWidth: w * 0.025, lineCap: .round))
            // Inner shade on the bottom of the front faces, like light passing through ice.
            ctx.fill(face([p(0.16, 0.66), p(0.52, 0.80), p(0.84, 0.64), p(0.86, 0.71), p(0.52, 0.90), p(0.14, 0.77)]),
                     with: .color(Color(hex: 0x6CC4EC).opacity(0.35)))
            }

            guard drawFront else { return }
            if part == .front {
                // Frosted front faces over whatever is frozen inside: tints it icy and softens it.
                // Kept very thin so the date keeps its full size and weight, like its neighbours.
                ctx.fill(left, with: .linearGradient(Gradient(colors: [.white.opacity(0.14), Color(hex: 0xBFE9FC).opacity(0.10)]),
                                                     startPoint: p(0.1, 0.3), endPoint: p(0.5, 0.9)))
                ctx.fill(right, with: .linearGradient(Gradient(colors: [Color(hex: 0xD6F3FF).opacity(0.12), Color(hex: 0x9ED8F4).opacity(0.10)]),
                                                      startPoint: p(0.5, 0.4), endPoint: p(0.9, 0.8)))
            }
            // White glints along the front edge and the side.
            var edge = Path(); edge.move(to: p(0.17, 0.58)); edge.addQuadCurve(to: p(0.19, 0.72), control: p(0.17, 0.66))
            ctx.stroke(edge, with: .color(.white.opacity(0.9)), style: StrokeStyle(lineWidth: w * 0.05, lineCap: .round))
            var corner = Path(); corner.move(to: p(0.84, 0.52)); corner.addLine(to: p(0.83, 0.66))
            ctx.stroke(corner, with: .color(.white.opacity(0.7)), style: StrokeStyle(lineWidth: w * 0.035, lineCap: .round))
            // Outline.
            ctx.stroke(outline, with: .color(Color(hex: 0x5BB8E6)),
                       style: StrokeStyle(lineWidth: max(1, w * 0.04), lineJoin: .round, dash: dashed ? [w * 0.09, w * 0.07] : []))
            // Snow piled on top, dripping down the two front edges.
            let snow = IceCube.snowPath(in: size)
            ctx.drawLayer { g in
                g.translateBy(x: 0, y: w * 0.025)
                g.fill(snow, with: .color(Color(hex: 0x6CC4EC).opacity(0.35))) // soft blue shadow under the snow
            }
            ctx.fill(snow, with: .linearGradient(Gradient(colors: [.white, Color(hex: 0xE4F5FF)]),
                                                 startPoint: p(0.5, 0.08), endPoint: p(0.5, 0.55)))
            ctx.stroke(snow, with: .color(Color(hex: 0x9FD8F2)), style: StrokeStyle(lineWidth: max(0.6, w * 0.022), lineJoin: .round))
        }
    }
}

extension IceCube {
    /// The snow cap outline in a 0…1 box: a lumpy top over the cube, with icicle-like drips.
    static let snowPoints: [(CGFloat, CGFloat)] = [
        // Top: hugs the cube's top outline with a soft heap.
        (0.08, 0.29), (0.22, 0.20), (0.36, 0.13), (0.50, 0.09), (0.64, 0.12), (0.79, 0.18), (0.92, 0.25),
        // Right front edge: two short icicle drips (a base/tip pair keeps them pointed after smoothing).
        (0.91, 0.31), (0.88, 0.33), (0.87, 0.42), (0.865, 0.49), (0.855, 0.42), (0.84, 0.35), (0.76, 0.38),
        (0.71, 0.40), (0.70, 0.48), (0.695, 0.55), (0.685, 0.48), (0.67, 0.42), (0.58, 0.46), (0.53, 0.48),
        // Left front edge: two more.
        (0.47, 0.46), (0.425, 0.44), (0.415, 0.51), (0.41, 0.57), (0.40, 0.51), (0.385, 0.43), (0.29, 0.39),
        (0.225, 0.37), (0.215, 0.44), (0.21, 0.50), (0.20, 0.44), (0.185, 0.35), (0.11, 0.33),
    ]

    /// Smooth closed curve through the snow points (midpoint quadratic smoothing).
    static func snowPath(in size: CGSize) -> Path {
        let pts = snowPoints.map { CGPoint(x: $0.0 * size.width, y: $0.1 * size.height) }
        func mid(_ a: CGPoint, _ b: CGPoint) -> CGPoint { CGPoint(x: (a.x + b.x) / 2, y: (a.y + b.y) / 2) }
        var path = Path()
        path.move(to: mid(pts[pts.count - 1], pts[0]))
        for i in pts.indices {
            path.addQuadCurve(to: mid(pts[i], pts[(i + 1) % pts.count]), control: pts[i])
        }
        path.closeSubpath()
        return path
    }
}

/// A hand-painted red ×: each stroke starts thick and tapers, with a slight curve.
struct BrushCross: View {
    var color = Color(hex: 0xE3262B)

    var body: some View {
        Canvas { ctx, size in
            let w = size.width, h = size.height
            func p(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: x * w, y: y * h) }
            for part in BrushCross.stroke(from: p(0.14, 0.12), control: p(0.40, 0.46), to: p(0.88, 0.86),
                                          startWidth: w * 0.21, endWidth: w * 0.07)
                + BrushCross.stroke(from: p(0.92, 0.12), control: p(0.52, 0.40), to: p(0.12, 0.90),
                                    startWidth: w * 0.19, endWidth: w * 0.09) {
                ctx.fill(part, with: .color(color))
            }
        }
    }

    /// A filled outline around a quadratic curve whose width shrinks from start to end.
    /// Returns separate pieces (body + round caps) so overlaps never punch holes in the fill.
    static func stroke(from a: CGPoint, control c: CGPoint, to b: CGPoint, startWidth: CGFloat, endWidth: CGFloat) -> [Path] {
        let steps = 24
        var leftSide: [CGPoint] = [], rightSide: [CGPoint] = []
        for i in 0...steps {
            let t = CGFloat(i) / CGFloat(steps), u = 1 - t
            let pt = CGPoint(x: u * u * a.x + 2 * u * t * c.x + t * t * b.x, y: u * u * a.y + 2 * u * t * c.y + t * t * b.y)
            let d = CGPoint(x: 2 * u * (c.x - a.x) + 2 * t * (b.x - c.x), y: 2 * u * (c.y - a.y) + 2 * t * (b.y - c.y))
            let len = max(0.001, (d.x * d.x + d.y * d.y).squareRoot())
            let half = (startWidth + (endWidth - startWidth) * t) / 2
            let n = CGPoint(x: -d.y / len * half, y: d.x / len * half)
            leftSide.append(CGPoint(x: pt.x + n.x, y: pt.y + n.y))
            rightSide.append(CGPoint(x: pt.x - n.x, y: pt.y - n.y))
        }
        var body = Path()
        body.addLines(leftSide + rightSide.reversed())
        body.closeSubpath()
        return [body,
                Path(ellipseIn: CGRect(x: a.x - startWidth / 2, y: a.y - startWidth / 2, width: startWidth, height: startWidth)),
                Path(ellipseIn: CGRect(x: b.x - endWidth / 2, y: b.y - endWidth / 2, width: endWidth, height: endWidth))]
    }
}

#Preview {
    HStack(spacing: 20) {
        ZStack { IceCube().frame(width: 38, height: 38); Text("23").font(.system(.callout, design: .rounded).bold()).foregroundStyle(Color(hex: 0x1E6F9E)) }
        ZStack { Text("6").foregroundStyle(.secondary); BrushCross().frame(width: 26, height: 26) }
        IceCube().frame(width: 120, height: 120)
        BrushCross().frame(width: 120, height: 120)
    }
    .padding()
}
