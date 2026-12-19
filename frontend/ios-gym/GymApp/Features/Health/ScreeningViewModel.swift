import Foundation

struct ScreeningRecord: Decodable, Equatable, Identifiable {
    let id: String
    let clearanceRequired: Bool
    let clearanceRecordedAt: String?
    let signedName: String

    var needsClearance: Bool { clearanceRequired && clearanceRecordedAt == nil }
}

private struct ScreeningPage: Decodable {
    let data: [ScreeningRecord]
}

/// Fill in my PAR-Q+ and see whether I still need a doctor's clearance.
@MainActor
final class ScreeningViewModel: ObservableObject {
    @Published private(set) var latest: ViewState<ScreeningRecord> = .loading
    @Published var answers: [String: Bool] = [:]
    @Published var signedName = ""
    @Published var signedOn = Date()
    @Published private(set) var saving = false
    @Published private(set) var problem: String?
    @Published private(set) var resultMessage: String?

    private let api: APIClient
    private let gymId: String
    private let clientId: String
    private let now: () -> Date

    init(api: APIClient, gymId: String, clientId: String, now: @escaping () -> Date = Date.init) {
        self.api = api
        self.gymId = gymId
        self.clientId = clientId
        self.now = now
    }

    private var path: String { "/gyms/\(gymId)/clients/\(clientId)/screenings" }

    var allAnswered: Bool { ParQQuestions.all.allSatisfy { answers[$0.id] != nil } }

    func load() async {
        latest = .loading
        do {
            let page: ScreeningPage = try await api.send(.get(path, query: ["limit": "1"]))
            latest = page.data.first.map { .success($0) } ?? .empty
        } catch let error as APIError {
            latest = .error(error)
        } catch {
            latest = .error(.unknown)
        }
    }

    /// The signature moment: midday UTC of the chosen day, never later than now.
    static func signatureInstant(for day: Date, now: Date) -> String {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(identifier: "UTC") ?? .current
        var parts = calendar.dateComponents([.year, .month, .day], from: day)
        parts.hour = 12
        let noon = calendar.date(from: parts) ?? now
        return ISO8601DateFormatter().string(from: min(noon, now))
    }

    func submit() async {
        guard allAnswered else {
            problem = "Answer every question with yes or no."
            return
        }
        guard !signedName.trimmingCharacters(in: .whitespaces).isEmpty else {
            problem = "Enter your signed name."
            return
        }
        saving = true
        problem = nil
        resultMessage = nil
        defer { saving = false }
        let body: [String: Any] = [
            "screening_type": "par_q_plus",
            "answers": answers,
            "signed_at": Self.signatureInstant(for: signedOn, now: now()),
            "signed_name": signedName.trimmingCharacters(in: .whitespaces)
        ]
        do {
            let data = try JSONSerialization.data(withJSONObject: body)
            let saved: ScreeningRecord = try await api.send(.post(path, body: data))
            resultMessage = saved.clearanceRequired
                ? "Saved. You need a doctor's clearance before training."
                : "Saved. No clearance needed."
            answers = [:]
            latest = .success(saved)
        } catch let error as APIError {
            problem = error.message
        } catch {
            problem = APIError.unknown.message
        }
    }
}
