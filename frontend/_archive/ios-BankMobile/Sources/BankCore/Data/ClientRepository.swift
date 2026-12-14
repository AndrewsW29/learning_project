import Foundation

public struct RemoteClientRepository: ClientRepository {
    private let api: APIClient
    private let base = "/api/clientes"
    public init(api: APIClient) { self.api = api }

    public func list() async throws -> [ClientDTO] {
        try await api.send([ClientDTO].self, method: .get, path: base)
    }
    public func find(nationalId: String) async throws -> ClientDTO {
        try await api.send(ClientDTO.self, method: .get, path: base + "/",
                           query: [URLQueryItem(name: "identificacion", value: nationalId)])
    }
    public func get(id: Int64) async throws -> ClientDTO {
        try await api.send(ClientDTO.self, method: .get, path: "\(base)/\(id)")
    }
    public func create(_ client: ClientDTO) async throws -> ClientDTO {
        try await api.send(ClientDTO.self, method: .post, path: base, body: try BankJSON.encoder.encode(client))
    }
    public func update(id: Int64, _ client: ClientDTO) async throws -> ClientDTO {
        try await api.send(ClientDTO.self, method: .put, path: "\(base)/\(id)", body: try BankJSON.encoder.encode(client))
    }
    public func delete(id: Int64) async throws -> ResponseDTO {
        try await api.send(ResponseDTO.self, method: .delete, path: "\(base)/\(id)")
    }
}
