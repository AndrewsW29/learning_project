import Foundation

public enum Gender: String, CaseIterable, Sendable { case masculino = "Masculino", femenino = "Femenino" }
public enum AccountType: String, CaseIterable, Sendable { case ahorro = "Ahorro", corriente = "Corriente" }
public enum MovementType: String, CaseIterable, Sendable { case transferencia = "Transferencia", deposito = "Deposito" }

/// Mirrors the backend validation rules documented in specs/002-banking-ui-design/data-model.md.
/// Every function returns an error message, or `nil` when the value is valid.
public enum Validators {
    static func text(_ value: String, min: Int, max: Int, message: String) -> String? {
        (min...max).contains(value.count) ? nil : message
    }

    // Client.persona.*
    public static func name(_ v: String) -> String? { text(v, min: 2, max: 16, message: "Por favor insertar un nombre correcto.") }
    public static func gender(_ v: String) -> String? {
        Gender(rawValue: v) != nil ? nil : "Por favor insertar un genero correcto."
    }
    public static func age(_ v: String) -> String? {
        guard let age = Int(v.trimmingCharacters(in: .whitespaces)), age >= 0 else {
            return "Por favor insertar una edad correcta."
        }
        return nil
    }
    public static func nationalId(_ v: String) -> String? { text(v, min: 2, max: 15, message: "Por favor insertar una identificación correcta.") }
    public static func address(_ v: String) -> String? { text(v, min: 2, max: 100, message: "Por favor insertar una dirección correcta.") }
    public static func telephone(_ v: String) -> String? { text(v, min: 2, max: 16, message: "Por favor insertar un teléfono correcto.") }
    // Client.contraseña
    public static func password(_ v: String) -> String? { text(v, min: 2, max: 16, message: "Por favor insertar una contraseña correcta.") }

    // Account.*
    public static func accountNumber(_ v: String) -> String? { text(v, min: 2, max: 20, message: "Por favor insertar una cuenta correcto.") }
    public static func accountType(_ v: String) -> String? {
        AccountType(rawValue: v) != nil ? nil : "Por favor insertar una cuenta correcto."
    }
    /// UI-only narrowing of Account.saldo_inicial: must be a number >= 0.
    public static func initialBalance(_ v: String) -> String? {
        guard let amount = Double(v.replacingOccurrences(of: ",", with: ".")), amount >= 0 else {
            return "Por favor insertar un saldo correcto."
        }
        return nil
    }
    /// Account.identificacion_cliente is a Long in the backend.
    public static func clientNationalId(_ v: String) -> String? {
        Int64(v) != nil ? nil : "Por favor insertar una identificación correcta."
    }

    // Movement.*
    public static func movementType(_ v: String) -> String? {
        MovementType(rawValue: v) != nil ? nil : "Por favor insertar un movimiento correcto."
    }
    public static func receiverAccount(_ v: String) -> String? {
        text(v, min: 2, max: 50, message: "Por favor insertar una cuenta correcta a la que se envia.")
    }
    public static func receiverAccountType(_ v: String) -> String? {
        AccountType(rawValue: v) != nil ? nil : "Por favor insertar un tipo de cuenta correcta a la que se envia."
    }
    /// UI-only narrowing of Movement.valor: must be a number > 0.
    public static func amount(_ v: String) -> String? {
        guard let amount = Double(v.replacingOccurrences(of: ",", with: ".")), amount > 0 else {
            return "Por favor insertar un valor correcto."
        }
        return nil
    }
}
