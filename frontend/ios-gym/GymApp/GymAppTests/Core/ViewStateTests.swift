import XCTest
@testable import GymApp

final class ViewStateTests: XCTestCase {
    func testAnEmptyListIsEmptyNotSuccess() {
        guard case .empty = ViewState<[Int]>.from([Int]()) else { return XCTFail("expected empty") }
    }

    func testAListWithItemsIsSuccess() {
        guard case let .success(items) = ViewState<[Int]>.from([1, 2]) else { return XCTFail("expected success") }
        XCTAssertEqual(items, [1, 2])
    }

    func testAnErrorKeepsItsMessageAndRequestId() {
        let state: ViewState<Int> = .error(.server(requestId: "req_9"))

        XCTAssertEqual(state.errorMessage, "Something went wrong. Try again.")
        XCTAssertEqual(state.requestId, "req_9")
        XCTAssertNil(ViewState<Int>.loading.errorMessage)
    }
}

final class RingLabelTests: XCTestCase {
    func testPairsTheRingWithItsNumber() {
        XCTAssertEqual(RingLabel.text(current: 956, target: 2238, unit: "kcal"), "956 of 2,238 kcal")
    }

    func testProgressStaysBetweenZeroAndOne() {
        XCTAssertEqual(RingLabel.progress(current: 1119, target: 2238), 0.5, accuracy: 0.001)
        XCTAssertEqual(RingLabel.progress(current: 3000, target: 2238), 1.0)
        XCTAssertEqual(RingLabel.progress(current: 10, target: 0), 0)
    }
}

final class ChipKindTests: XCTestCase {
    func testEveryKindHasASymbolSoColourIsNeverTheOnlySignal() {
        for kind in ChipKind.allCases { XCTAssertFalse(kind.symbol.isEmpty) }
    }
}
