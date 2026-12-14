import Foundation
import Observation

public enum ClientField: String, CaseIterable, Sendable {
    case name, gender, age, nationalId, address, telephone, password
}

/// Form logic for creating or editing a client. Validation mirrors the backend rules
/// (specs/002-banking-ui-design/data-model.md: Client.persona.*, Client.contraseña, Client.estado).
@MainActor
@Observable
public final class ClientFormViewModel {
    public var name = ""
    public var gender = ""
    public var age = ""
    public var nationalId = ""
    public var address = ""
    public var telephone = ""
    public var password = ""
    public var isActive = true

    public private(set) var errors: [ClientField: String] = [:]
    public private(set) var isSubmitting = false
    public private(set) var savedClient: ClientDTO?
    public private(set) var submissionError: UIError?

    private let repository: ClientRepository
    private let editingId: Int64?

    public init(repository: ClientRepository, editing client: ClientDTO? = nil) {
        self.repository = repository
        self.editingId = client?.id
        if let client {
            name = client.person?.name ?? ""
            gender = client.person?.gender ?? ""
            age = client.person?.age.description ?? ""
            nationalId = client.person?.nationalId ?? ""
            address = client.person?.address ?? ""
            telephone = client.person?.telephone ?? ""
            password = client.password ?? ""
            isActive = client.status ?? true
        }
    }

    private func message(for field: ClientField) -> String? {
        switch field {
        case .name: Validators.name(name)
        case .gender: Validators.gender(gender)
        case .age: Validators.age(age)
        case .nationalId: Validators.nationalId(nationalId)
        case .address: Validators.address(address)
        case .telephone: Validators.telephone(telephone)
        case .password: Validators.password(password)
        }
    }

    /// Validate-on-blur: show the error once the user leaves the field.
    public func blur(_ field: ClientField) { errors[field] = message(for: field) }

    /// Clear the error as soon as the value becomes valid.
    public func didChange(_ field: ClientField) {
        guard errors[field] != nil, message(for: field) == nil else { return }
        errors[field] = nil
    }

    @discardableResult
    public func validateAll() -> Bool {
        for field in ClientField.allCases { errors[field] = message(for: field) }
        return errors.isEmpty
    }

    func makeDTO() -> ClientDTO {
        ClientDTO(
            id: editingId,
            person: PersonDTO(name: name, gender: gender, age: Int(age) ?? 0, nationalId: nationalId,
                              address: address, telephone: telephone),
            password: password,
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
                savedClient = try await repository.update(id: editingId, makeDTO())
            } else {
                savedClient = try await repository.create(makeDTO())
            }
        } catch let error as UIError {
            submissionError = error
        } catch {
            submissionError = .unknown(error.localizedDescription)
        }
    }
}
