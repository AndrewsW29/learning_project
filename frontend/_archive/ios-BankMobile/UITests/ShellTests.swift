import XCTest

final class ShellTests: UITestCase {
    func testFiveTabsRenderAndPreserveState() {
        let titles = ["Inicio", "Clientes", "Cuentas", "Movimientos", "Reporte"]
        for title in titles {
            XCTAssertTrue(app.tabBars.buttons[title].waitForExistence(timeout: 5), "missing tab \(title)")
        }
        openTab("Clientes")
        XCTAssertTrue(app.staticTexts["Jose Lema"].waitForExistence(timeout: 5))
        openTab("Cuentas")
        openTab("Clientes")
        XCTAssertTrue(app.staticTexts["Jose Lema"].exists)
    }
}
