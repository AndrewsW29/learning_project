import Foundation

struct AppNotification: Decodable, Identifiable, Equatable {
    let id: String
    let kind: String
    let title: String
    let body: String
    let createdAt: String
    let readAt: String?

    var isUnread: Bool { readAt == nil }
}

private struct NotificationPage: Decodable {
    let data: [AppNotification]
}

/// The signed-in person's notifications in the active gym: the in-app list and the bell count.
@MainActor
final class NotificationsViewModel: ObservableObject {
    @Published private(set) var state: ViewState<[AppNotification]> = .loading

    private let api: APIClient
    private let gymId: () -> String?

    init(api: APIClient, gymId: @escaping () -> String?) {
        self.api = api
        self.gymId = gymId
    }

    var unreadCount: Int {
        if case let .success(items) = state { return items.filter(\.isUnread).count }
        return 0
    }

    static func bellLabel(unread: Int) -> String {
        "Notifications, \(unread == 0 ? "none" : String(unread)) unread"
    }

    func load() async {
        guard let gym = gymId() else {
            state = .empty
            return
        }
        state = .loading
        do {
            let page: NotificationPage = try await api.send(.get("/gyms/\(gym)/notifications", query: ["limit": "25"]))
            state = ViewState<[AppNotification]>.from(page.data)
        } catch let error as APIError {
            state = .error(error)
        } catch {
            state = .error(.unknown)
        }
    }

    func markRead(_ id: String) async {
        guard let gym = gymId(), case let .success(items) = state else { return }
        do {
            let updated: AppNotification = try await api.send(.post("/gyms/\(gym)/notifications/\(id)/read"))
            state = .success(items.map { $0.id == id ? updated : $0 })
        } catch {
            // The list stays as it is; the person can try again.
        }
    }

    func markAllRead() async {
        guard case let .success(items) = state else { return }
        for item in items where item.isUnread {
            await markRead(item.id)
        }
    }
}
