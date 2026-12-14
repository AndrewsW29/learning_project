import XCTest
@testable import BankCore

final class DTOTests: XCTestCase {
    func testClientDecodesSpanishKeysAndStringBoolean() throws {
        let client = try BankJSON.decoder.decode(ClientDTO.self, from: Data(clientJSON.utf8))
        XCTAssertEqual(client.person?.name, "Jose Lema")
        XCTAssertEqual(client.person?.nationalId, "1234")
        XCTAssertEqual(client.password, "1234")
        XCTAssertEqual(client.status, true) // Client.estado arrives as "true"
    }

    func testStatusFalseString() throws {
        let json = #"{"id":2,"estado":"false"}"#
        let client = try BankJSON.decoder.decode(ClientDTO.self, from: Data(json.utf8))
        XCTAssertEqual(client.status, false)
    }

    func testAccountDecodes() throws {
        let account = try BankJSON.decoder.decode(AccountDTO.self, from: Data(accountJSON.utf8))
        XCTAssertEqual(account.accountNumber, "478758")
        XCTAssertEqual(account.accountType, "Ahorro")
        XCTAssertEqual(account.initialBalance, 2000.0)
        XCTAssertEqual(account.clientNationalId, 1234)
        XCTAssertEqual(account.status, true)
    }

    func testMovementDateRoundTrip() throws {
        let movement = try BankJSON.decoder.decode(MovementDTO.self, from: Data(movementJSON.utf8))
        XCTAssertEqual(movement.transferAmount, 150.5)
        let date = try XCTUnwrap(movement.transferDate)
        XCTAssertEqual(BankDate.string(from: date), "2026-01-15 10:30:00")

        let encoded = try BankJSON.encoder.encode(movement)
        let object = try XCTUnwrap(JSONSerialization.jsonObject(with: encoded) as? [String: Any])
        XCTAssertEqual(object["fecha_transferencia"] as? String, "2026-01-15 10:30:00")
        XCTAssertEqual(object["tipo_movimiento"] as? String, "Transferencia")
    }

    func testReportDayFormat() {
        let date = BankDate.date(from: "2026-03-09 23:59:59")!
        XCTAssertEqual(BankDate.day(from: date), "2026-03-09")
    }

    func testResponseDTODecodesMensaje() throws {
        let response = try BankJSON.decoder.decode(ResponseDTO.self, from: Data(#"{"id":3,"mensaje":"Eliminado"}"#.utf8))
        XCTAssertEqual(response.message, "Eliminado")
    }
}
