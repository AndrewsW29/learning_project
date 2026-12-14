import XCTest
@testable import GymApp

final class SyncQueueTests: XCTestCase {
    private func request(_ name: String) -> QueuedRequest {
        QueuedRequest(id: UUID(), method: "PUT", path: "/sets/\(name)", body: Data(name.utf8), createdAt: Date())
    }

    private final class Recorder {
        var sent: [String] = []
        var failures: [String: Error] = [:]

        func send(_ item: QueuedRequest) async throws {
            if let error = failures[item.path] { throw error }
            sent.append(item.path)
        }
    }

    func testSendsInTheOrderTheyWereQueued() async {
        let recorder = Recorder()
        let queue = SyncQueue(store: InMemoryOutbox(), send: recorder.send)
        queue.enqueue(request("a"))
        queue.enqueue(request("b"))
        queue.enqueue(request("c"))

        await queue.flush()

        XCTAssertEqual(recorder.sent, ["/sets/a", "/sets/b", "/sets/c"])
        XCTAssertTrue(queue.pending.isEmpty)
    }

    func testStopsAtTheFirstNetworkFailureAndKeepsTheRestInOrder() async {
        let recorder = Recorder()
        recorder.failures["/sets/b"] = APIError.network
        let queue = SyncQueue(store: InMemoryOutbox(), send: recorder.send)
        ["a", "b", "c"].forEach { queue.enqueue(request($0)) }

        await queue.flush()

        XCTAssertEqual(recorder.sent, ["/sets/a"])
        XCTAssertEqual(queue.pending.map(\.path), ["/sets/b", "/sets/c"])

        recorder.failures = [:]
        await queue.flush()
        XCTAssertEqual(recorder.sent, ["/sets/a", "/sets/b", "/sets/c"])
    }

    func testARejectedRequestMovesAsideAndTheRestContinue() async {
        let recorder = Recorder()
        recorder.failures["/sets/b"] = APIError.validation(detail: "RPE must be 1 to 10", fields: [])
        let queue = SyncQueue(store: InMemoryOutbox(), send: recorder.send)
        ["a", "b", "c"].forEach { queue.enqueue(request($0)) }

        await queue.flush()

        XCTAssertEqual(recorder.sent, ["/sets/a", "/sets/c"])
        XCTAssertEqual(queue.failed.map(\.path), ["/sets/b"])
        XCTAssertTrue(queue.pending.isEmpty)
    }

    func testAnExpiredSignInPausesTheQueueWithoutLosingAnything() async {
        let recorder = Recorder()
        recorder.failures["/sets/a"] = APIError.unauthorized
        let queue = SyncQueue(store: InMemoryOutbox(), send: recorder.send)
        ["a", "b"].forEach { queue.enqueue(request($0)) }

        await queue.flush()

        XCTAssertEqual(queue.pending.count, 2)
        XCTAssertTrue(queue.failed.isEmpty)
    }

    func testSurvivesARestartBecauseItIsStored() async {
        let store = InMemoryOutbox()
        SyncQueue(store: store, send: { _ in }).enqueue(request("a"))

        let restarted = SyncQueue(store: store, send: { _ in })

        XCTAssertEqual(restarted.pending.map(\.path), ["/sets/a"])
    }

    func testTwoFlushesAtOnceDoNotSendTwice() async {
        let recorder = Recorder()
        let queue = SyncQueue(store: InMemoryOutbox(), send: recorder.send)
        queue.enqueue(request("a"))

        async let first: Void = queue.flush()
        async let second: Void = queue.flush()
        _ = await (first, second)

        XCTAssertEqual(recorder.sent, ["/sets/a"])
    }

    func testTheFileStoreKeepsItemsAcrossInstances() throws {
        let url = FileManager.default.temporaryDirectory.appendingPathComponent("outbox-\(UUID().uuidString).json")
        defer { try? FileManager.default.removeItem(at: url) }
        let item = request("a")

        FileOutboxStore(url: url).save(OutboxSnapshot(pending: [item], failed: []))
        let loaded = FileOutboxStore(url: url).load()

        XCTAssertEqual(loaded.pending, [item])
    }
}
