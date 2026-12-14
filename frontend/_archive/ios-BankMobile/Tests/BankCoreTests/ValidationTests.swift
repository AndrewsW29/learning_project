import XCTest
@testable import BankCore

/// Boundaries follow specs/002-banking-ui-design/data-model.md.
final class ValidationTests: XCTestCase {
    func testNameBounds() { // Client.persona.nombre 2–16
        XCTAssertNotNil(Validators.name("a"))
        XCTAssertNil(Validators.name("ab"))
        XCTAssertNil(Validators.name(String(repeating: "a", count: 16)))
        XCTAssertNotNil(Validators.name(String(repeating: "a", count: 17)))
    }

    func testGenderValueSet() { // Client.persona.genero
        XCTAssertNil(Validators.gender("Masculino"))
        XCTAssertNil(Validators.gender("Femenino"))
        XCTAssertNotNil(Validators.gender("Otro"))
        XCTAssertNotNil(Validators.gender(""))
    }

    func testAge() { // Client.persona.edad integer
        XCTAssertNil(Validators.age("30"))
        XCTAssertNotNil(Validators.age("abc"))
        XCTAssertNotNil(Validators.age("-1"))
        XCTAssertNotNil(Validators.age(""))
    }

    func testNationalIdAddressTelephonePassword() {
        XCTAssertNotNil(Validators.nationalId("1"))
        XCTAssertNil(Validators.nationalId(String(repeating: "1", count: 15)))
        XCTAssertNotNil(Validators.nationalId(String(repeating: "1", count: 16)))
        XCTAssertNil(Validators.address(String(repeating: "a", count: 100)))
        XCTAssertNotNil(Validators.address(String(repeating: "a", count: 101)))
        XCTAssertNil(Validators.telephone(String(repeating: "1", count: 16)))
        XCTAssertNotNil(Validators.telephone(String(repeating: "1", count: 17)))
        XCTAssertNil(Validators.password("12"))
        XCTAssertNotNil(Validators.password("1"))
        XCTAssertNotNil(Validators.password(String(repeating: "1", count: 17)))
    }

    func testAccountRules() {
        XCTAssertNil(Validators.accountNumber(String(repeating: "1", count: 20)))
        XCTAssertNotNil(Validators.accountNumber(String(repeating: "1", count: 21)))
        XCTAssertNil(Validators.accountType("Ahorro"))
        XCTAssertNil(Validators.accountType("Corriente"))
        XCTAssertNotNil(Validators.accountType("Invalid"))
        XCTAssertNil(Validators.initialBalance("0"))
        XCTAssertNil(Validators.initialBalance("10,5"))
        XCTAssertNotNil(Validators.initialBalance("-1"))
        XCTAssertNil(Validators.clientNationalId("1234"))
        XCTAssertNotNil(Validators.clientNationalId("12a"))
    }

    func testMovementRules() {
        XCTAssertNil(Validators.movementType("Transferencia"))
        XCTAssertNil(Validators.movementType("Deposito"))
        XCTAssertNotNil(Validators.movementType("Retiro"))
        XCTAssertNil(Validators.receiverAccount("12"))
        XCTAssertNotNil(Validators.receiverAccount(String(repeating: "1", count: 51)))
        XCTAssertNil(Validators.receiverAccountType("Corriente"))
        XCTAssertNotNil(Validators.receiverAccountType("x"))
        XCTAssertNil(Validators.amount("0.01"))
        XCTAssertNotNil(Validators.amount("0"))
    }
}
