import XCTest
@testable import GymApp

@MainActor
final class NotificationsViewModelTests: XCTestCase {
    private func note(_ id: String, read: Bool) -> String {
        let readAt = read ? "\"2026-12-13T11:00:00Z\"" : "null"
        return #"{"id":"\#(id)","kind":"injury_recorded","title":"Title \#(id)","body":"Body \#(id)","#
            + #""created_at":"2026-12-13T10:00:00Z","read_at":\#(readAt)}"#
    }

    private func model(_ replies: [StubTransport.Reply], gym: String? = "gym-a") -> (NotificationsViewModel, StubTransport) {
        let transport = StubTransport(replies)
        let api = APIClient(baseURL: URL(string: "https://api.test/v1")!, transport: transport, tokenProvider: { "t" })
        return (NotificationsViewModel(api: api, gymId: { gym }), transport)
    }

    func testLoadsTheListAndCountsUnread() async {
        let body = #"{"data":[\#(note("1", read: false)),\#(note("2", read: true)),\#(note("3", read: false))],"pagination":{"has_more":false}}"#
        let (viewModel, transport) = model([.ok(body)])

        await viewModel.load()

        guard case let .success(items) = viewModel.state else { return XCTFail("expected success") }
        XCTAssertEqual(items.count, 3)
        XCTAssertEqual(viewModel.unreadCount, 2)
        XCTAssertEqual(transport.requests[0].url?.absoluteString, "https://api.test/v1/gyms/gym-a/notifications?limit=25")
    }

    func testAnEmptyListIsTheEmptyState() async {
        let (viewModel, _) = model([.ok(#"{"data":[],"pagination":{"has_more":false}}"#)])

        await viewModel.load()

        guard case .empty = viewModel.state else { return XCTFail("expected empty") }
        XCTAssertEqual(viewModel.unreadCount, 0)
    }

    func testAFailureIsTheErrorStateAndRetryWorks() async {
        let ok = #"{"data":[\#(note("1", read: false))],"pagination":{"has_more":false}}"#
        let (viewModel, _) = model([.ok("{}", status: 500), .ok(ok)])

        await viewModel.load()
        guard case .error = viewModel.state else { return XCTFail("expected error") }

        await viewModel.load()
        guard case .success = viewModel.state else { return XCTFail("expected success after retry") }
    }

    func testMarkingReadUpdatesTheItemAndTheCount() async {
        let list = #"{"data":[\#(note("1", read: false))],"pagination":{"has_more":false}}"#
        let (viewModel, transport) = model([.ok(list), .ok(note("1", read: true))])
        await viewModel.load()

        await viewModel.markRead("1")

        XCTAssertEqual(viewModel.unreadCount, 0)
        XCTAssertEqual(transport.requests[1].httpMethod, "POST")
        XCTAssertEqual(transport.requests[1].url?.path, "/v1/gyms/gym-a/notifications/1/read")
    }

    func testMarkAllReadOnlyTouchesUnreadOnes() async {
        let list = #"{"data":[\#(note("1", read: false)),\#(note("2", read: true)),\#(note("3", read: false))],"pagination":{"has_more":false}}"#
        let (viewModel, transport) = model([.ok(list), .ok(note("1", read: true)), .ok(note("3", read: true))])
        await viewModel.load()

        await viewModel.markAllRead()

        XCTAssertEqual(transport.requests.count, 3)
        XCTAssertEqual(viewModel.unreadCount, 0)
    }

    func testNoActiveGymMeansNothingIsLoaded() async {
        let (viewModel, transport) = model([], gym: nil)

        await viewModel.load()

        XCTAssertTrue(transport.requests.isEmpty)
        guard case .empty = viewModel.state else { return XCTFail("expected empty") }
    }

    func testTheAccessibleLabelSaysHowManyAreUnread() {
        XCTAssertEqual(NotificationsViewModel.bellLabel(unread: 0), "Notifications, none unread")
        XCTAssertEqual(NotificationsViewModel.bellLabel(unread: 3), "Notifications, 3 unread")
    }
}

final class DeviceRegistrarTests: XCTestCase {
    private func registrar(_ transport: StubTransport, defaults: UserDefaults) -> DeviceRegistrar {
        let api = APIClient(baseURL: URL(string: "https://api.test/v1")!, transport: transport, tokenProvider: { "t" })
        return DeviceRegistrar(api: api, defaults: defaults)
    }

    private func freshDefaults() -> UserDefaults {
        UserDefaults(suiteName: "test-\(UUID().uuidString)")!
    }

    func testRegistersThePhoneWithTheTokenAsHex() async throws {
        let transport = StubTransport([.ok("{}", status: 201)])

        try await registrar(transport, defaults: freshDefaults()).register(token: Data([0x0A, 0xFF, 0x10]))

        let request = transport.requests[0]
        XCTAssertEqual(request.httpMethod, "PUT")
        XCTAssertTrue(request.url?.path.hasPrefix("/v1/device-tokens/") ?? false)
        let body = String(data: request.httpBody ?? Data(), encoding: .utf8) ?? ""
        XCTAssertTrue(body.contains("\"platform\":\"ios\""))
        XCTAssertTrue(body.contains("\"token\":\"0aff10\""))
    }

    func testTheSameDeviceKeepsTheSameIdSoAReplayIsSafe() async throws {
        let defaults = freshDefaults()
        let transport = StubTransport([.ok("{}", status: 201), .ok("{}", status: 200)])
        let sut = registrar(transport, defaults: defaults)

        try await sut.register(token: Data([1]))
        try await sut.register(token: Data([2]))

        XCTAssertEqual(transport.requests[0].url, transport.requests[1].url)
    }

    func testTokenHexIsLowercaseAndZeroPadded() {
        XCTAssertEqual(DeviceRegistrar.hex(Data([0x00, 0x0B, 0xAB])), "000bab")
    }
}
