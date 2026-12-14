import XCTest

final class RobustnessTests: UITestCase {
    override func configure(_ app: XCUIApplication) {
        app.launchArguments += ["-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityXXXL"]
    }

    func testLargestDynamicTypeStillShowsContent() {
        openTab("Clientes")
        XCTAssertTrue(app.staticTexts["Jose Lema"].waitForExistence(timeout: 5))
    }

    func testRotationKeepsContent() {
        openTab("Clientes")
        XCUIDevice.shared.orientation = .landscapeLeft
        XCTAssertTrue(app.staticTexts["Jose Lema"].waitForExistence(timeout: 5))
        XCUIDevice.shared.orientation = .portrait
    }
}
