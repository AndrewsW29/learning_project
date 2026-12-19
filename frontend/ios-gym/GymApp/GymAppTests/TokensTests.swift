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

    func testTypographyKeepsTheDesignSizesAtTheDefaultTextSize() {
        XCTAssertEqual(Tokens.Typography.largeTitleSpec.size, 34)
        XCTAssertEqual(Tokens.Typography.titleSpec.size, 22)
        XCTAssertEqual(Tokens.Typography.headlineSpec.size, 17)
        XCTAssertEqual(Tokens.Typography.bodySpec.size, 17)
        XCTAssertEqual(Tokens.Typography.subheadSpec.size, 15)
        XCTAssertEqual(Tokens.Typography.footnoteSpec.size, 13)
    }

    func testTypographyGrowsWithTheTextSizeSetting() {
        let spec = Tokens.Typography.bodySpec
        let base = UIFont.systemFont(ofSize: spec.size, weight: spec.weight)
        let metrics = UIFontMetrics(forTextStyle: spec.style)
        let normal = metrics.scaledFont(
            for: base, compatibleWith: UITraitCollection(preferredContentSizeCategory: .large))
        let accessibility = metrics.scaledFont(
            for: base, compatibleWith: UITraitCollection(preferredContentSizeCategory: .accessibilityExtraLarge))
        XCTAssertEqual(normal.pointSize, 17)
        XCTAssertGreaterThan(accessibility.pointSize, normal.pointSize)
    }

    func testRadiiMatchTheDesign() {
        XCTAssertEqual(Tokens.Radius.card, 16)
        XCTAssertEqual(Tokens.Radius.row, 12)
    }
}
