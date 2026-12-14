import BankCore
import Foundation

/// Composition root: builds repositories against the API gateway only.
struct AppEnvironment {
    let clients: ClientRepository
    let accounts: AccountRepository
    let movements: MovementRepository

    static func live() -> AppEnvironment {
        let useStub = ProcessInfo.processInfo.arguments.contains("-UITEST_STUB")
        let baseURL = (Bundle.main.object(forInfoDictionaryKey: "API_BASE_URL") as? String) ?? "http://localhost:89"
        let transport: HTTPTransport = useStub ? UITestTransport() : URLSessionTransport()
        let api = APIClient(baseURL: baseURL, transport: transport)
        return AppEnvironment(
            clients: RemoteClientRepository(api: api),
            accounts: RemoteAccountRepository(api: api),
            movements: RemoteMovementRepository(api: api)
        )
    }
}
