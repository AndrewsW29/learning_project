import SwiftUI
import XCTest
@testable import GymApp

final class TokensTests: XCTestCase {
    func testHexColorSplitsChannels() {
        let resolved = Color(hex: 0x0A6CE0).resolve(in: EnvironmentValues())
        XCTAssertEqual(Double(resolved.red), 10.0 / 255.0, accuracy: 0.01)
        XCTAssertEqual(Double(resolved.green), 108.0 / 255.0, accuracy: 0.01)
        XCTAssertEqual(Double(resolved.blue), 224.0 / 255.0, accuracy: 0.01)
    }

    func testTypographyMatchesDesignScale() {
        XCTAssertEqual(Tokens.Radius.card, 16)
        XCTAssertEqual(Tokens.Radius.row, 12)
    }
}
