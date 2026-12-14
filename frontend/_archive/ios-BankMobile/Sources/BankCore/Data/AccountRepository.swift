import Foundation

public struct RemoteAccountRepository: AccountRepository {
    private let api: APIClient
    private let base = "/api/cuentas"
    public init(api: APIClient) { self.api = api }

    public func list() async throws -> [AccountDTO] {
        try await api.send([AccountDTO].self, method: .get, path: base)
    }
    public func get(id: Int64) async throws -> AccountDTO {
        try await api.send(AccountDTO.self, method: .get, path: "\(base)/\(id)")
    }
    public func create(_ account: AccountDTO) async throws -> AccountDTO {
        try await api.send(AccountDTO.self, method: .post, path: base, body: try BankJSON.encoder.encode(account))
    }
    public func update(id: Int64, _ account: AccountDTO) async throws -> AccountDTO {
        try await api.send(AccountDTO.self, method: .put, path: "\(base)/\(id)", body: try BankJSON.encoder.encode(account))
    }
    public func delete(id: Int64) async throws -> ResponseDTO {
        try await api.send(ResponseDTO.self, method: .delete, path: "\(base)/\(id)")
    }
}
