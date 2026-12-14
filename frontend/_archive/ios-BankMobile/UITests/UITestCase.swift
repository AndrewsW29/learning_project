import XCTest

/// Base class: launches the app against the deterministic in-app stub backend (no network needed).
class UITestCase: XCTestCase {
    var app: XCUIApplication!

    override func setUpWithError() throws {
        continueAfterFailure = false
        app = XCUIApplication()
        app.launchArguments += ["-UITEST_STUB"]
        configure(app)
        app.launch()
    }

    /// Subclasses add launch arguments or environment before launch.
    func configure(_ app: XCUIApplication) {}

    func openTab(_ name: String) {
        let tab = app.tabBars.buttons[name]
        if tab.waitForExistence(timeout: 5) { tab.tap() } else { app.staticTexts[name].firstMatch.tap() }
    }
}
