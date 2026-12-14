import XCTest
@testable import BankCore

final class ViewStateTests: XCTestCase {
    func testEmptyListMapsToEmptyState() {
        XCTAssertEqual(listState([Int]()), .empty)
    }

    func testNonEmptyListMapsToSuccess() {
        XCTAssertEqual(listState([1, 2]), .success([1, 2]))
    }

    func testUIErrorEquality() {
        XCTAssertEqual(UIError.validation("x"), UIError.validation("x"))
        XCTAssertNotEqual(UIError.network, UIError.serviceUnavailable)
    }
}
