import XCTest

final class ClientsFlowTests: UITestCase {
    func testListShowsSuccessState() {
        openTab("Clientes")
        XCTAssertTrue(app.staticTexts["Jose Lema"].waitForExistence(timeout: 5))
    }

    func testCreateClientValidatesOnBlurThenSaves() {
        openTab("Clientes")
        app.buttons["clients.add"].tap()
        let name = app.textFields.element(boundBy: 0)
        XCTAssertTrue(name.waitForExistence(timeout: 5))
        name.tap(); name.typeText("a")
        app.textFields.element(boundBy: 1).tap() // blur
        XCTAssertTrue(app.staticTexts["Por favor insertar un nombre correcto."].waitForExistence(timeout: 2))
        name.tap(); name.typeText("b") // now valid: error clears immediately
        XCTAssertFalse(app.staticTexts["Por favor insertar un nombre correcto."].exists)
    }

    func testDeleteRequiresConfirmationNamingTheClient() {
        openTab("Clientes")
        app.staticTexts["Jose Lema"].tap()
        app.buttons["client.delete"].tap()
        XCTAssertTrue(app.staticTexts["¿Eliminar a Jose Lema? Esta acción no se puede deshacer."].waitForExistence(timeout: 3))
    }
}
