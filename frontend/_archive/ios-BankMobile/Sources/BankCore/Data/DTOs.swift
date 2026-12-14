import Foundation

/// JSON coding shared by every DTO. Dates use the backend format `yyyy-MM-dd HH:mm:ss` (UTC).
public enum BankJSON {
    public static var decoder: JSONDecoder { JSONDecoder() }
    public static var encoder: JSONEncoder { JSONEncoder() }
}

public enum BankDate {
    public static let pattern = "yyyy-MM-dd HH:mm:ss"

    private static func formatter(_ pattern: String) -> DateFormatter {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.timeZone = TimeZone(secondsFromGMT: 0)
        formatter.dateFormat = pattern
        return formatter
    }

    public static func string(from date: Date) -> String { formatter(pattern).string(from: date) }
    public static func date(from string: String) -> Date? { formatter(pattern).date(from: string) }
    /// Query-parameter format for the report endpoint (`fechaInicio`, `fechaFin`).
    public static func day(from date: Date) -> String { formatter("yyyy-MM-dd").string(from: date) }
}

/// Backend serializes `estado` as the JSON string "true"/"false"; accept both strings and booleans.
private func decodeFlexibleBool<K: CodingKey>(_ container: KeyedDecodingContainer<K>, _ key: K) throws -> Bool? {
    if let value = try? container.decodeIfPresent(Bool.self, forKey: key) { return value }
    if let text = try? container.decodeIfPresent(String.self, forKey: key) {
        return text.lowercased() == "true"
    }
    return nil
}

public struct PersonDTO: Codable, Equatable, Sendable {
    public var id: Int64?
    public var name: String
    public var gender: String
    public var age: Int
    public var nationalId: String
    public var address: String
    public var telephone: String

    public init(id: Int64? = nil, name: String, gender: String, age: Int,
                nationalId: String, address: String, telephone: String) {
        self.id = id; self.name = name; self.gender = gender; self.age = age
        self.nationalId = nationalId; self.address = address; self.telephone = telephone
    }

    enum CodingKeys: String, CodingKey {
        case id
        case name = "nombre", gender = "genero", age = "edad"
        case nationalId = "identificacion", address = "direccion", telephone = "telefono"
    }
}

public struct ClientDTO: Codable, Equatable, Sendable {
    public var id: Int64?
    public var person: PersonDTO?
    public var password: String?
    public var status: Bool?

    public init(id: Int64? = nil, person: PersonDTO?, password: String? = nil, status: Bool? = nil) {
        self.id = id; self.person = person; self.password = password; self.status = status
    }

    enum CodingKeys: String, CodingKey {
        case id, person = "persona", password = "contraseña", status = "estado"
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        id = try container.decodeIfPresent(Int64.self, forKey: .id)
        person = try container.decodeIfPresent(PersonDTO.self, forKey: .person)
        password = try container.decodeIfPresent(String.self, forKey: .password)
        status = try decodeFlexibleBool(container, .status)
    }
}

public struct AccountDTO: Codable, Equatable, Sendable {
    public var id: Int64?
    public var clientNationalId: Int64?
    public var client: ClientDTO?
    public var accountNumber: String
    public var accountType: String
    public var initialBalance: Double?
    public var status: Bool?

    public init(id: Int64? = nil, clientNationalId: Int64? = nil, client: ClientDTO? = nil,
                accountNumber: String, accountType: String,
                initialBalance: Double? = nil, status: Bool? = nil) {
        self.id = id; self.clientNationalId = clientNationalId; self.client = client
        self.accountNumber = accountNumber; self.accountType = accountType
        self.initialBalance = initialBalance; self.status = status
    }

    enum CodingKeys: String, CodingKey {
        case id
        case clientNationalId = "identificacion_cliente", client = "cliente"
        case accountNumber = "numero_cuenta", accountType = "tipo_cuenta"
        case initialBalance = "saldo_inicial", status = "estado"
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        id = try container.decodeIfPresent(Int64.self, forKey: .id)
        clientNationalId = try container.decodeIfPresent(Int64.self, forKey: .clientNationalId)
        client = try container.decodeIfPresent(ClientDTO.self, forKey: .client)
        accountNumber = try container.decode(String.self, forKey: .accountNumber)
        accountType = try container.decode(String.self, forKey: .accountType)
        initialBalance = try container.decodeIfPresent(Double.self, forKey: .initialBalance)
        status = try decodeFlexibleBool(container, .status)
    }
}

public struct MovementDTO: Codable, Equatable, Sendable {
    public var id: Int64?
    public var account: AccountDTO?
    public var movementType: String
    public var receiverAccount: String
    public var receiverAccountType: String
    public var transferAmount: Double?
    public var transferDate: Date?

    public init(id: Int64? = nil, account: AccountDTO? = nil, movementType: String,
                receiverAccount: String, receiverAccountType: String,
                transferAmount: Double? = nil, transferDate: Date? = nil) {
        self.id = id; self.account = account; self.movementType = movementType
        self.receiverAccount = receiverAccount; self.receiverAccountType = receiverAccountType
        self.transferAmount = transferAmount; self.transferDate = transferDate
    }

    enum CodingKeys: String, CodingKey {
        case id, account = "cuenta", movementType = "tipo_movimiento"
        case receiverAccount = "cuenta_receptora", receiverAccountType = "tipo_cuenta_receptora"
        case transferAmount = "valor", transferDate = "fecha_transferencia"
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        id = try container.decodeIfPresent(Int64.self, forKey: .id)
        account = try container.decodeIfPresent(AccountDTO.self, forKey: .account)
        movementType = try container.decode(String.self, forKey: .movementType)
        receiverAccount = try container.decode(String.self, forKey: .receiverAccount)
        receiverAccountType = try container.decode(String.self, forKey: .receiverAccountType)
        transferAmount = try container.decodeIfPresent(Double.self, forKey: .transferAmount)
        if let text = try container.decodeIfPresent(String.self, forKey: .transferDate) {
            transferDate = BankDate.date(from: text)
        } else {
            transferDate = nil
        }
    }

    public func encode(to encoder: Encoder) throws {
        var container = encoder.container(keyedBy: CodingKeys.self)
        try container.encodeIfPresent(id, forKey: .id)
        try container.encodeIfPresent(account, forKey: .account)
        try container.encode(movementType, forKey: .movementType)
        try container.encode(receiverAccount, forKey: .receiverAccount)
        try container.encode(receiverAccountType, forKey: .receiverAccountType)
        try container.encodeIfPresent(transferAmount, forKey: .transferAmount)
        try container.encodeIfPresent(transferDate.map(BankDate.string(from:)), forKey: .transferDate)
    }
}

/// Response of DELETE endpoints: `{ "id": ..., "mensaje": "..." }`.
public struct ResponseDTO: Codable, Equatable, Sendable {
    public var id: Int64?
    public var message: String

    public init(id: Int64? = nil, message: String) { self.id = id; self.message = message }

    enum CodingKeys: String, CodingKey { case id, message = "mensaje" }
}
