import BankCore
import SwiftUI

struct EmptyStateView: View {
    let title: LocalizedStringKey
    var actionTitle: LocalizedStringKey?
    var action: (() -> Void)?

    var body: some View {
        ContentUnavailableView {
            Label(title, systemImage: "tray")
        } actions: {
            if let actionTitle, let action {
                Button(actionTitle, action: action).buttonStyle(.borderedProminent)
            }
        }
    }
}

struct ErrorStateView: View {
    let error: UIError
    let retry: () -> Void

    private var content: (title: LocalizedStringKey, message: LocalizedStringKey, icon: String) {
        switch error {
        case .network: ("state.offline.title", "state.offline.message", "wifi.slash")
        case .serviceUnavailable: ("state.unavailable.title", "state.unavailable.message", "server.rack")
        case let .validation(text), let .unknown(text): ("state.error.title", LocalizedStringKey(text), "exclamationmark.triangle")
        }
    }

    var body: some View {
        ContentUnavailableView {
            Label(content.title, systemImage: content.icon)
        } description: {
            Text(content.message)
        } actions: {
            Button("common.retry", action: retry)
                .buttonStyle(.borderedProminent)
                .frame(minHeight: Tokens.minTarget)
        }
    }
}

/// Skeleton rows shown while loading (> 100 ms).
struct SkeletonView: View {
    var rows = 6
    @State private var pulse = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        List(0..<rows, id: \.self) { _ in
            RoundedRectangle(cornerRadius: Tokens.Radius.control)
                .fill(.quaternary)
                .frame(height: 44)
                .opacity(pulse ? 0.5 : 1)
                .listRowSeparator(.hidden)
        }
        .listStyle(.plain)
        .accessibilityLabel(Text("state.loading"))
        .onAppear {
            guard !reduceMotion else { return }
            withAnimation(.easeInOut(duration: 0.9).repeatForever()) { pulse = true }
        }
    }
}

struct StatusChip: View {
    let isActive: Bool

    var body: some View {
        Text(isActive ? "field.active" : "field.inactive")
            .font(.caption.weight(.semibold))
            .padding(.horizontal, Tokens.Spacing.sm)
            .padding(.vertical, Tokens.Spacing.xs)
            .background((isActive ? Tokens.Palette.success : Color.gray).opacity(0.15), in: Capsule())
            .foregroundStyle(isActive ? Tokens.Palette.success : Color.secondary)
    }
}

/// Renders the four states of a `ViewState` list (loading, empty, error, success).
struct StatefulList<Item: Sendable, Row: View>: View {
    let state: ViewState<[Item]>
    var emptyTitle: LocalizedStringKey = "state.empty.title"
    var emptyActionTitle: LocalizedStringKey?
    var onEmptyAction: (() -> Void)?
    let retry: () -> Void
    @ViewBuilder let content: ([Item]) -> Row

    var body: some View {
        switch state {
        case .loading: SkeletonView()
        case .empty: EmptyStateView(title: emptyTitle, actionTitle: emptyActionTitle, action: onEmptyAction)
        case let .error(error): ErrorStateView(error: error, retry: retry)
        case let .success(items): content(items)
        }
    }
}
