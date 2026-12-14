import XCTest

final class MovementsFlowTests: UITestCase {
    func testListShowsMovement() {
        openTab("Movimientos")
        XCTAssertTrue(app.staticTexts["Transferencia"].waitForExistence(timeout: 5))
    }

    func testDeleteRequiresConfirmationNamingTheMovement() {
        openTab("Movimientos")
        app.staticTexts["Transferencia"].tap()
        app.buttons["Eliminar"].firstMatch.tap()
        XCTAssertTrue(app.staticTexts["¿Eliminar el movimiento hacia 225487? Esta acción no se puede deshacer."].waitForExistence(timeout: 3))
    }

    func testReportReturnsMovements() {
        openTab("Reporte")
        app.buttons["report.run"].tap()
        XCTAssertTrue(app.staticTexts["Transferencia"].waitForExistence(timeout: 5))
    }
}
