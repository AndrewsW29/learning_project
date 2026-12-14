import SwiftUI

enum ChipKind: CaseIterable {
    case onTrack, attention, safety, info

    var symbol: String {
        switch self {
        case .onTrack: return "✓"
        case .attention: return "!"
        case .safety: return "⚠"
        case .info: return "i"
        }
    }

    var foreground: Color {
        switch self {
        case .onTrack: return Tokens.Colors.onTrackText
        case .attention: return Tokens.Colors.attentionText
        case .safety: return Tokens.Colors.safetyText
        case .info: return Tokens.Colors.infoText
        }
    }

    var background: Color {
        switch self {
        case .onTrack: return Tokens.Colors.onTrackFill
        case .attention: return Tokens.Colors.attentionFill
        case .safety: return Tokens.Colors.safetyFill
        case .info: return Tokens.Colors.infoFill
        }
    }
}

/// Status chip. The text always says the status; colour only reinforces it.
struct StatusChipView: View {
    let kind: ChipKind
    let label: String

    var body: some View {
        HStack(spacing: 4) {
            Text(kind.symbol).accessibilityHidden(true)
            Text(label)
        }
        .font(Tokens.Typography.footnote)
        .padding(.horizontal, 10)
        .padding(.vertical, 2)
        .foregroundStyle(kind.foreground)
        .background(kind.background, in: Capsule())
    }
}

enum RingLabel {
    static func text(current: Int, target: Int, unit: String) -> String {
        "\(format(current)) of \(format(target)) \(unit)"
    }

    static func progress(current: Int, target: Int) -> Double {
        guard target > 0 else { return 0 }
        return min(1, max(0, Double(current) / Double(target)))
    }

    private static func format(_ value: Int) -> String {
        let formatter = NumberFormatter()
        formatter.numberStyle = .decimal
        formatter.locale = Locale(identifier: "en_US")
        return formatter.string(from: NSNumber(value: value)) ?? "\(value)"
    }
}

/// A ring is never shown alone: the number sits in the middle and is read by VoiceOver.
struct RingView: View {
    let current: Int
    let target: Int
    let unit: String
    var tint: Color = Tokens.Colors.accent

    var body: some View {
        ZStack {
            Circle().stroke(Tokens.Colors.separator, lineWidth: 10)
            Circle()
                .trim(from: 0, to: RingLabel.progress(current: current, target: target))
                .stroke(tint, style: StrokeStyle(lineWidth: 10, lineCap: .round))
                .rotationEffect(.degrees(-90))
            Text(RingLabel.text(current: current, target: target, unit: unit))
                .font(Tokens.Typography.subhead)
                .monospacedDigit()
                .multilineTextAlignment(.center)
                .padding(16)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(RingLabel.text(current: current, target: target, unit: unit))
    }
}

/// Shows the right thing for each of the four states; `content` is drawn on success.
struct ViewStateView<Value, Content: View>: View {
    let state: ViewState<Value>
    var emptyMessage = "Nothing here yet."
    var onRetry: () -> Void = {}
    @ViewBuilder var content: (Value) -> Content

    var body: some View {
        switch state {
        case .loading:
            ProgressView("Loading…").frame(maxWidth: .infinity, minHeight: 120)
        case .empty:
            Text(emptyMessage).font(Tokens.Typography.body).foregroundStyle(Tokens.Colors.secondary)
                .frame(maxWidth: .infinity, minHeight: 120)
        case let .error(error):
            VStack(spacing: 8) {
                Text(error.message).font(Tokens.Typography.body)
                if let id = error.requestId { Text("Request id: \(id)").font(Tokens.Typography.footnote) }
                Button("Retry", action: onRetry)
                    .frame(minWidth: 44, minHeight: 44)
                    .buttonStyle(.borderedProminent)
            }
            .frame(maxWidth: .infinity, minHeight: 120)
            .accessibilityElement(children: .contain)
        case let .success(value):
            content(value)
        }
    }
}
