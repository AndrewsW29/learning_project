import XCTest
@testable import GymApp

@MainActor
final class ScreeningViewModelTests: XCTestCase {
    private let now = ISO8601DateFormatter().date(from: "2026-12-19T10:00:00Z")!

    private func model(_ replies: [StubTransport.Reply]) -> (ScreeningViewModel, StubTransport) {
        let transport = StubTransport(replies)
        let api = APIClient(baseURL: URL(string: "https://api.test/v1")!, transport: transport, tokenProvider: { "t" })
        let viewModel = ScreeningViewModel(api: api, gymId: "gym-a", clientId: "c1", now: { self.now })
        return (viewModel, transport)
    }

    private func saved(required: Bool) -> String {
        #"{"id":"s1","clearance_required":\#(required),"clearance_recorded_at":null,"signed_name":"Chris"}"#
    }

    private func answerAll(_ viewModel: ScreeningViewModel, yes: Set<String> = []) {
        for question in ParQQuestions.all { viewModel.answers[question.id] = yes.contains(question.id) }
        viewModel.signedName = "Chris Client"
    }

    func testHasTheSevenQuestionsTheBackendExpects() {
        XCTAssertEqual(ParQQuestions.all.map(\.id), [
            "q1_heart_condition", "q2_chest_pain_activity", "q3_chest_pain_rest", "q4_dizziness",
            "q5_bone_joint", "q6_blood_pressure_drug", "q7_other_reason"
        ])
    }

    func testLoadsTheLatestScreeningOrTheEmptyState() async {
        let (withOne, transport) = model([.ok(#"{"data":[\#(saved(required: true))]}"#)])
        await withOne.load()
        guard case let .success(record) = withOne.latest else { return XCTFail("expected success") }
        XCTAssertTrue(record.needsClearance)
        XCTAssertEqual(transport.requests[0].url?.absoluteString,
                       "https://api.test/v1/gyms/gym-a/clients/c1/screenings?limit=1")

        let (none, _) = model([.ok(#"{"data":[]}"#)])
        await none.load()
        guard case .empty = none.latest else { return XCTFail("expected empty") }
    }

    func testALoadFailureIsTheErrorStateAndRetryWorks() async {
        let (viewModel, _) = model([.ok("{}", status: 500), .ok(#"{"data":[]}"#)])
        await viewModel.load()
        guard case .error = viewModel.latest else { return XCTFail("expected error") }
        await viewModel.load()
        guard case .empty = viewModel.latest else { return XCTFail("expected empty after retry") }
    }

    func testWillNotSendUntilEveryQuestionIsAnsweredAndSigned() async {
        let (viewModel, transport) = model([])

        await viewModel.submit()
        XCTAssertEqual(viewModel.problem, "Answer every question with yes or no.")

        answerAll(viewModel)
        viewModel.signedName = "  "
        await viewModel.submit()
        XCTAssertEqual(viewModel.problem, "Enter your signed name.")
        XCTAssertTrue(transport.requests.isEmpty)
    }

    func testAllNoIsSavedAndNoClearanceIsNeeded() async throws {
        let (viewModel, transport) = model([.ok(saved(required: false))])
        answerAll(viewModel)

        await viewModel.submit()

        XCTAssertEqual(viewModel.resultMessage, "Saved. No clearance needed.")
        XCTAssertNil(viewModel.problem)
        let body = try JSONSerialization.jsonObject(with: XCTUnwrap(transport.requests[0].httpBody)) as? [String: Any]
        XCTAssertEqual(body?["screening_type"] as? String, "par_q_plus")
        XCTAssertEqual((body?["answers"] as? [String: Bool])?.count, 7)
        XCTAssertEqual(body?["signed_name"] as? String, "Chris Client")
    }

    func testAYesSaysClearanceIsNeeded() async {
        let (viewModel, _) = model([.ok(saved(required: true))])
        answerAll(viewModel, yes: ["q4_dizziness"])

        await viewModel.submit()

        XCTAssertEqual(viewModel.resultMessage, "Saved. You need a doctor's clearance before training.")
        guard case let .success(record) = viewModel.latest else { return XCTFail("expected success") }
        XCTAssertTrue(record.needsClearance)
    }

    func testAFailedSaveKeepsTheAnswers() async {
        let (viewModel, _) = model([.ok("{}", status: 500)])
        answerAll(viewModel, yes: ["q1_heart_condition"])

        await viewModel.submit()

        XCTAssertNotNil(viewModel.problem)
        XCTAssertEqual(viewModel.answers["q1_heart_condition"], true)
    }

    func testTheSignatureIsMiddayUtcAndNeverInTheFuture() {
        let past = ISO8601DateFormatter().date(from: "2026-12-01T03:00:00Z")!
        XCTAssertEqual(ScreeningViewModel.signatureInstant(for: past, now: now), "2026-12-01T12:00:00Z")
        XCTAssertEqual(ScreeningViewModel.signatureInstant(for: now, now: now), "2026-12-19T10:00:00Z")
    }
}

final class MyProfileClientTests: XCTestCase {
    func testFindsTheClientProfileOfAClientMembership() throws {
        let json = #"""
        {"user":{"full_name":"C","preferred_name":null,"phone":null,"display_units":null},
         "memberships":[{"role":"trainer","gym_id":"g2","client_id":null},{"role":"client","gym_id":"g1","client_id":"c1"}]}
        """#
        let decoder = JSONDecoder()
        decoder.keyDecodingStrategy = .convertFromSnakeCase
        let me = try decoder.decode(MyProfile.self, from: Data(json.utf8))

        XCTAssertEqual(me.clientProfile?.gymId, "g1")
        XCTAssertEqual(me.clientProfile?.clientId, "c1")
    }

    func testStaffOnlyHaveNoClientProfile() throws {
        let json = #"{"user":{"full_name":"T"},"memberships":[{"role":"trainer","gym_id":"g","client_id":null}]}"#
        let decoder = JSONDecoder()
        decoder.keyDecodingStrategy = .convertFromSnakeCase
        XCTAssertNil(try decoder.decode(MyProfile.self, from: Data(json.utf8)).clientProfile)
    }
}
