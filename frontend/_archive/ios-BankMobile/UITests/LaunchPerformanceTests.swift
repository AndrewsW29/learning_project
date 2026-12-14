import XCTest

final class LaunchPerformanceTests: XCTestCase {
    /// Target: cold launch to a usable home screen in under 2 seconds.
    func testColdLaunchUnderTwoSeconds() {
        let app = XCUIApplication()
        app.launchArguments += ["-UITEST_STUB"]
        let start = Date()
        app.launch()
        XCTAssertTrue(app.tabBars.buttons["Inicio"].waitForExistence(timeout: 2))
        XCTAssertLessThan(Date().timeIntervalSince(start), 2.0)
    }
}
