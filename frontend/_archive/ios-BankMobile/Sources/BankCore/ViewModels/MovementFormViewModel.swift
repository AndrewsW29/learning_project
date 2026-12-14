import Foundation
import Observation

public enum MovementField: String, CaseIterable, Sendable {
    case movementType, receiverAccount, receiverAccountType, amount
}

/// Form logic for movements (specs/002-banking-ui-design/data-model.md: Movement.tipo_movimiento,
/// Movement.cuenta_receptora, Movement.tipo_cuenta_receptora, Movement.valor,
/// Movement.fecha_transferencia).
@MainActor
@Observable
public final class MovementFormViewModel {
    public var account: AccountDTO?
    public var movementType = ""
    public var receiverAccount = ""
    public var receiverAccountType = ""
    public var amount = ""
    public var transferDate = Date()

    public private(set) var errors: [MovementField: String] = [:]
    public private(set) var accountError: String?
    public private(set) var isSubmitting = false
    public private(set) var savedMovement: MovementDTO?
    public private(set) var submissionError: UIError?

    private let repository: MovementRepository
    private let editingId: Int64?

    public init(repository: MovementRepository, editing movement: MovementDTO? = nil) {
        self.repository = repository
        self.editingId = movement?.id
        if let movement {
            account = movement.account
            movementType = movement.movementType
            receiverAccount = movement.receiverAccount
            receiverAccountType = movement.receiverAccountType
            amount = movement.transferAmount.map { String($0) } ?? ""
            transferDate = movement.transferDate ?? Date()
        }
    }

    private func message(for field: MovementField) -> String? {
        switch field {
        case .movementType: Validators.movementType(movementType)
        case .receiverAccount: Validators.receiverAccount(receiverAccount)
        case .receiverAccountType: Validators.receiverAccountType(receiverAccountType)
        case .amount: Validators.amount(amount)
        }
    }

    public func blur(_ field: MovementField) { errors[field] = message(for: field) }

    public func didChange(_ field: MovementField) {
        guard errors[field] != nil, message(for: field) == nil else { return }
        errors[field] = nil
    }

    @discardableResult
    public func validateAll() -> Bool {
        for field in MovementField.allCases { errors[field] = message(for: field) }
        accountError = account == nil ? "Seleccione una cuenta de origen." : nil
        return errors.isEmpty && accountError == nil
    }

    func makeDTO() -> MovementDTO {
        MovementDTO(
            id: editingId,
            account: account,
            movementType: movementType,
            receiverAccount: receiverAccount,
            receiverAccountType: receiverAccountType,
            transferAmount: Double(amount.replacingOccurrences(of: ",", with: ".")),
            transferDate: transferDate
        )
    }

    public func submit() async {
        guard validateAll() else { return }
        isSubmitting = true
        submissionError = nil
        defer { isSubmitting = false }
        do {
            if let editingId {
                savedMovement = try await repository.update(id: editingId, makeDTO())
            } else {
                savedMovement = try await repository.create(makeDTO())
            }
        } catch let error as UIError {
            submissionError = error
        } catch {
            submissionError = .unknown(error.localizedDescription)
        }
    }
}
