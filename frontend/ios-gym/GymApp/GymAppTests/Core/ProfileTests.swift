import XCTest
@testable import GymApp

@MainActor
final class ProfileViewModelTests: XCTestCase {
    private let me = #"""
    {"user":{"id":"u1","email":"c@example.com","full_name":"Chris Client","preferred_name":"Chris","phone":"+1 555 0142","locale":"en","display_units":"imperial"},"is_platform_admin":false,"memberships":[{"role":"client"},{"role":"gym_admin"}]}
    """#

    private func model(_ replies: [StubTransport.Reply]) -> (ProfileViewModel, StubTransport) {
        let transport = StubTransport(replies)
        let api = APIClient(baseURL: URL(string: "https://api.test/v1")!, transport: transport, tokenProvider: { "t" })
        return (ProfileViewModel(api: api), transport)
    }

    func testLoadsMyProfileAndUnits() async {
        let (viewModel, transport) = model([.ok(me)])

        await viewModel.load()

        guard case let .success(profile) = viewModel.state else { return XCTFail("expected success") }
        XCTAssertEqual(profile.roleSummary, "client · gym admin")
        XCTAssertEqual(viewModel.fullName, "Chris Client")
        XCTAssertEqual(viewModel.units, .imperial)
        XCTAssertEqual(transport.requests[0].url?.absoluteString, "https://api.test/v1/me")
    }

    func testAFailureIsTheErrorStateAndRetryWorks() async {
        let (viewModel, _) = model([.ok("{}", status: 500), .ok(me)])

        await viewModel.load()
        guard case .error = viewModel.state else { return XCTFail("expected error") }

        await viewModel.load()
        guard case .success = viewModel.state else { return XCTFail("expected success after retry") }
    }

    func testSavingPatchesTheUnitsAndClearsEmptyFieldsWithNull() async throws {
        let (viewModel, transport) = model([.ok(me), .ok("{}")])
        await viewModel.load()
        viewModel.units = .metric
        viewModel.phone = "  "

        await viewModel.save()

        XCTAssertTrue(viewModel.saved)
        let request = transport.requests[1]
        XCTAssertEqual(request.httpMethod, "PATCH")
        let body = try JSONSerialization.jsonObject(with: XCTUnwrap(request.httpBody)) as? [String: Any]
        XCTAssertEqual(body?["display_units"] as? String, "metric")
        XCTAssertTrue(body?["phone"] is NSNull)
        XCTAssertEqual(body?["preferred_name"] as? String, "Chris")
    }

    func testABlankNameIsNotSent() async {
        let (viewModel, transport) = model([.ok(me)])
        await viewModel.load()
        viewModel.fullName = "   "

        await viewModel.save()

        XCTAssertEqual(transport.requests.count, 1)
        XCTAssertEqual(viewModel.problem, "Enter your name.")
    }

    func testAFailedSaveKeepsWhatWasTypedAndSaysWhy() async {
        let (viewModel, _) = model([.ok(me), .ok("{}", status: 500)])
        await viewModel.load()
        viewModel.fullName = "New Name"

        await viewModel.save()

        XCTAssertFalse(viewModel.saved)
        XCTAssertNotNil(viewModel.problem)
        XCTAssertEqual(viewModel.fullName, "New Name")
    }
}

final class UnitSystemTests: XCTestCase {
    func testConvertsWeightBothWays() {
        XCTAssertEqual(UnitSystem.kgToLb(84.7), 186.7)
        XCTAssertEqual(UnitSystem.lbToKg(186.7), 84.7)
    }

    func testConvertsLengthBothWays() {
        XCTAssertEqual(UnitSystem.cmToInches(178), 70.1)
        XCTAssertEqual(UnitSystem.inchesToCm(70), 177.8)
    }

    func testFormatsInTheChosenSystem() {
        XCTAssertEqual(UnitSystem.metric.formatWeight(kg: 84.7), "84.7 kg")
        XCTAssertEqual(UnitSystem.imperial.formatWeight(kg: 84.7), "186.7 lb")
        XCTAssertEqual(UnitSystem.metric.formatHeight(cm: 178), "178 cm")
        XCTAssertEqual(UnitSystem.imperial.formatHeight(cm: 178), "5 ft 10 in")
    }
}
