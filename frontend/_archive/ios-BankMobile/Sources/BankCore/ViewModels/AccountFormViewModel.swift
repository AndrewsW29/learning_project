import Foundation
import Observation

public enum AccountField: String, CaseIterable, Sendable {
    case accountNumber, accountType, initialBalance, clientNationalId
}

/// Form logic for accounts (specs/002-banking-ui-design/data-model.md: Account.numero_cuenta,
/// Account.tipo_cuenta, Account.saldo_inicial, Account.estado, Account.identificacion_cliente).
@MainActor
@Observable
public final class AccountFormViewModel {
    public var accountNumber = ""
    public var accountType = ""
    public var initialBalance = ""
    public var clientNationalId = ""
    public var isActive = true

    public private(set) var errors: [AccountField: String] = [:]
    public private(set) var isSubmitting = false
    public private(set) var savedAccount: AccountDTO?
    public private(set) var submissionError: UIError?

    private let repository: AccountRepository
    private let editingId: Int64?

    public init(repository: AccountRepository, editing account: AccountDTO? = nil) {
        self.repository = repository
        self.editingId = account?.id
        if let account {
            accountNumber = account.accountNumber
            accountType = account.accountType
            initialBalance = account.initialBalance.map { String($0) } ?? ""
            clientNationalId = account.clientNationalId.map { String($0) } ?? ""
            isActive = account.status ?? true
        }
    }

    private func message(for field: AccountField) -> String? {
        switch field {
        case .accountNumber: Validators.accountNumber(accountNumber)
        case .accountType: Validators.accountType(accountType)
        case .initialBalance: Validators.initialBalance(initialBalance)
        case .clientNationalId: Validators.clientNationalId(clientNationalId)
        }
    }

    public func blur(_ field: AccountField) { errors[field] = message(for: field) }

    public func didChange(_ field: AccountField) {
        guard errors[field] != nil, message(for: field) == nil else { return }
        errors[field] = nil
    }

    @discardableResult
    public func validateAll() -> Bool {
        for field in AccountField.allCases { errors[field] = message(for: field) }
        return errors.isEmpty
    }

    func makeDTO() -> AccountDTO {
        AccountDTO(
            id: editingId,
            clientNationalId: Int64(clientNationalId),
            accountNumber: accountNumber,
            accountType: accountType,
            initialBalance: Double(initialBalance.replacingOccurrences(of: ",", with: ".")),
            status: isActive
        )
    }

    public func submit() async {
        guard validateAll() else { return }
        isSubmitting = true
        submissionError = nil
        defer { isSubmitting = false }
        do {
            if let editingId {
                savedAccount = try await repository.update(id: editingId, makeDTO())
            } else {
                savedAccount = try await repository.create(makeDTO())
            }
        } catch let error as UIError {
            submissionError = error
        } catch {
            submissionError = .unknown(error.localizedDescription)
        }
    }
}
