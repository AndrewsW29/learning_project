import Foundation

public protocol ClientRepository: Sendable {
    func list() async throws -> [ClientDTO]
    func find(nationalId: String) async throws -> ClientDTO
    func get(id: Int64) async throws -> ClientDTO
    func create(_ client: ClientDTO) async throws -> ClientDTO
    func update(id: Int64, _ client: ClientDTO) async throws -> ClientDTO
    func delete(id: Int64) async throws -> ResponseDTO
}

public protocol AccountRepository: Sendable {
    func list() async throws -> [AccountDTO]
    func get(id: Int64) async throws -> AccountDTO
    func create(_ account: AccountDTO) async throws -> AccountDTO
    func update(id: Int64, _ account: AccountDTO) async throws -> AccountDTO
    func delete(id: Int64) async throws -> ResponseDTO
}

public protocol MovementRepository: Sendable {
    func list() async throws -> [MovementDTO]
    func get(id: Int64) async throws -> MovementDTO
    func create(_ movement: MovementDTO) async throws -> MovementDTO
    func update(id: Int64, _ movement: MovementDTO) async throws -> MovementDTO
    func delete(id: Int64) async throws -> ResponseDTO
    func report(from: Date, to: Date) async throws -> [MovementDTO]
}
