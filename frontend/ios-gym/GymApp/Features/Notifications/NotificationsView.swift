import SwiftUI

/// Bell button with the unread count; opens the list.
struct NotificationsBell: View {
    @ObservedObject var viewModel: NotificationsViewModel
    @State private var showing = false

    var body: some View {
        Button { showing = true } label: {
            ZStack(alignment: .topTrailing) {
                Image(systemName: "bell").font(.system(size: 20)).frame(minWidth: 44, minHeight: 44)
                if viewModel.unreadCount > 0 {
                    Text("\(viewModel.unreadCount)")
                        .font(Tokens.Typography.footnote).foregroundStyle(.white)
                        .padding(.horizontal, 6).background(Tokens.Colors.accent, in: Capsule())
                }
            }
        }
        .accessibilityLabel(NotificationsViewModel.bellLabel(unread: viewModel.unreadCount))
        .sheet(isPresented: $showing) { NotificationsView(viewModel: viewModel) }
        .task { await viewModel.load() }
    }
}

struct NotificationsView: View {
    @ObservedObject var viewModel: NotificationsViewModel

    var body: some View {
        NavigationStack {
            ViewStateView(state: viewModel.state, emptyMessage: "You are all caught up.",
                          onRetry: { Task { await viewModel.load() } }, content: { items in
                List(items) { item in
                    Button { Task { await viewModel.markRead(item.id) } } label: {
                        VStack(alignment: .leading, spacing: 2) {
                            HStack {
                                Text(item.title).font(Tokens.Typography.body)
                                if item.isUnread { StatusChipView(kind: .info, label: "New") }
                            }
                            Text(item.body).font(Tokens.Typography.subhead).foregroundStyle(Tokens.Colors.secondary)
                        }
                        .frame(minHeight: 44, alignment: .leading)
                    }
                }
            })
            .navigationTitle("Notifications")
            .toolbar { Button("Mark all as read") { Task { await viewModel.markAllRead() } } }
        }
    }
}
