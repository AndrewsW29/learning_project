import Foundation

struct QueuedRequest: Codable, Equatable, Identifiable {
    let id: UUID
    let method: String
    let path: String
    let body: Data?
    let createdAt: Date
}

struct OutboxSnapshot: Codable, Equatable {
    var pending: [QueuedRequest]
    var failed: [QueuedRequest]
}

protocol OutboxStore {
    func load() -> OutboxSnapshot
    func save(_ snapshot: OutboxSnapshot)
}

final class InMemoryOutbox: OutboxStore {
    private var snapshot = OutboxSnapshot(pending: [], failed: [])
    func load() -> OutboxSnapshot { snapshot }
    func save(_ snapshot: OutboxSnapshot) { self.snapshot = snapshot }
}

/// Keeps the queue on disk so nothing logged offline is lost if the app is closed.
final class FileOutboxStore: OutboxStore {
    private let url: URL

    init(url: URL) { self.url = url }

    func load() -> OutboxSnapshot {
        guard let data = try? Data(contentsOf: url),
              let snapshot = try? JSONDecoder().decode(OutboxSnapshot.self, from: data) else {
            return OutboxSnapshot(pending: [], failed: [])
        }
        return snapshot
    }

    func save(_ snapshot: OutboxSnapshot) {
        guard let data = try? JSONEncoder().encode(snapshot) else { return }
        try? data.write(to: url, options: .atomic)
    }
}

/// Offline outbox: requests are kept in order and sent when the network is back.
/// The requests are idempotent PUTs with client-made ids, so a repeat is always safe.
final class SyncQueue {
    private let store: OutboxStore
    private let send: (QueuedRequest) async throws -> Void
    private var snapshot: OutboxSnapshot
    private var isFlushing = false

    init(store: OutboxStore, send: @escaping (QueuedRequest) async throws -> Void) {
        self.store = store
        self.send = send
        snapshot = store.load()
    }

    var pending: [QueuedRequest] { snapshot.pending }
    var failed: [QueuedRequest] { snapshot.failed }

    func enqueue(_ request: QueuedRequest) {
        snapshot.pending.append(request)
        store.save(snapshot)
    }

    /// Sends everything in order. Stops on problems that a retry can fix; sets aside what the server rejects.
    func flush() async {
        guard !isFlushing else { return }
        isFlushing = true
        defer { isFlushing = false }

        while let next = snapshot.pending.first {
            do {
                try await send(next)
                snapshot.pending.removeFirst()
            } catch let error as APIError where Self.isPermanent(error) {
                snapshot.pending.removeFirst()
                snapshot.failed.append(next)
            } catch {
                break
            }
            store.save(snapshot)
        }
        store.save(snapshot)
    }

    private static func isPermanent(_ error: APIError) -> Bool {
        switch error {
        case .validation, .notFound, .forbidden, .conflict: return true
        default: return false
        }
    }
}
