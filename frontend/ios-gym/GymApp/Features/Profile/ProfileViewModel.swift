import Foundation

struct MyProfile: Decodable, Equatable {
    struct User: Decodable, Equatable {
        let fullName: String
        let preferredName: String?
        let phone: String?
        let displayUnits: String?
    }

    struct Membership: Decodable, Equatable {
        let role: String
        let gymId: String?
        let clientId: String?
    }

    let user: User
    let memberships: [Membership]

    /// Where the person's own client profile lives (gym and client id), when they are a client.
    var clientProfile: (gymId: String, clientId: String)? {
        for membership in memberships {
            if membership.role == "client", let gym = membership.gymId, let client = membership.clientId {
                return (gym, client)
            }
        }
        return nil
    }

    var roleSummary: String {
        memberships.map { $0.role.replacingOccurrences(of: "_", with: " ") }.joined(separator: " · ")
    }
}

/// View and update my profile and units (GET and PATCH /me).
@MainActor
final class ProfileViewModel: ObservableObject {
    @Published private(set) var state: ViewState<MyProfile> = .loading
    @Published var fullName = ""
    @Published var preferredName = ""
    @Published var phone = ""
    @Published var units: UnitSystem = .metric
    @Published private(set) var saving = false
    @Published private(set) var saved = false
    @Published private(set) var problem: String?

    private let api: APIClient

    init(api: APIClient) { self.api = api }

    var nameIsValid: Bool { !fullName.trimmingCharacters(in: .whitespaces).isEmpty }

    func load() async {
        state = .loading
        do {
            let me: MyProfile = try await api.send(.get("/me"))
            fullName = me.user.fullName
            preferredName = me.user.preferredName ?? ""
            phone = me.user.phone ?? ""
            units = UnitSystem(rawValue: me.user.displayUnits ?? "") ?? .metric
            state = .success(me)
        } catch let error as APIError {
            state = .error(error)
        } catch {
            state = .error(.unknown)
        }
    }

    /// Sends every field; an empty optional field is sent as null so it is cleared.
    func save() async {
        guard nameIsValid else {
            problem = "Enter your name."
            return
        }
        saving = true
        saved = false
        problem = nil
        defer { saving = false }
        let body: [String: Any] = [
            "full_name": fullName.trimmingCharacters(in: .whitespaces),
            "preferred_name": Self.textOrNull(preferredName),
            "phone": Self.textOrNull(phone),
            "display_units": units.rawValue
        ]
        do {
            let data = try JSONSerialization.data(withJSONObject: body)
            try await api.sendData(.patch("/me", body: data))
            saved = true
        } catch let error as APIError {
            problem = error.message
        } catch {
            problem = APIError.unknown.message
        }
    }

    private static func textOrNull(_ value: String) -> Any {
        let trimmed = value.trimmingCharacters(in: .whitespaces)
        return trimmed.isEmpty ? NSNull() : trimmed
    }
}
