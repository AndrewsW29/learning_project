import XCTest

final class OfflineTests: UITestCase {
    override func configure(_ app: XCUIApplication) { app.launchArguments += ["-UITEST_OFFLINE"] }

    func testOfflineStateShowsRetry() {
        openTab("Clientes")
        XCTAssertTrue(app.staticTexts["Sin conexión"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.buttons["Reintentar"].exists)
    }
}
