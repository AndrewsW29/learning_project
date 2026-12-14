import Foundation

public struct RemoteMovementRepository: MovementRepository {
    private let api: APIClient
    private let base = "/api/movimientos"
    public init(api: APIClient) { self.api = api }

    public func list() async throws -> [MovementDTO] {
        try await api.send([MovementDTO].self, method: .get, path: base)
    }
    public func get(id: Int64) async throws -> MovementDTO {
        try await api.send(MovementDTO.self, method: .get, path: "\(base)/\(id)")
    }
    public func create(_ movement: MovementDTO) async throws -> MovementDTO {
        try await api.send(MovementDTO.self, method: .post, path: base, body: try BankJSON.encoder.encode(movement))
    }
    public func update(id: Int64, _ movement: MovementDTO) async throws -> MovementDTO {
        try await api.send(MovementDTO.self, method: .put, path: "\(base)/\(id)", body: try BankJSON.encoder.encode(movement))
    }
    public func delete(id: Int64) async throws -> ResponseDTO {
        try await api.send(ResponseDTO.self, method: .delete, path: "\(base)/\(id)")
    }
    public func report(from: Date, to: Date) async throws -> [MovementDTO] {
        try await api.send([MovementDTO].self, method: .get, path: base + "/reporte", query: [
            URLQueryItem(name: "fechaInicio", value: BankDate.day(from: from)),
            URLQueryItem(name: "fechaFin", value: BankDate.day(from: to))
        ])
    }
}
