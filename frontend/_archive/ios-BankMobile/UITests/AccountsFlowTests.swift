import XCTest

final class AccountsFlowTests: UITestCase {
    func testListAndDetails() {
        openTab("Cuentas")
        XCTAssertTrue(app.staticTexts["478758"].waitForExistence(timeout: 5))
        app.staticTexts["478758"].tap()
        XCTAssertTrue(app.staticTexts["Movimientos recientes"].waitForExistence(timeout: 5))
    }

    func testDeleteRequiresConfirmationNamingTheAccount() {
        openTab("Cuentas")
        app.staticTexts["478758"].tap()
        app.buttons["Eliminar"].firstMatch.tap()
        XCTAssertTrue(app.staticTexts["¿Eliminar la cuenta 478758? Esta acción no se puede deshacer."].waitForExistence(timeout: 3))
    }
}
