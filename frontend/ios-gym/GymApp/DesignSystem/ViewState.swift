import Foundation

/// Every screen shows loading, empty, error and success (constitution VIII).
enum ViewState<Value> {
    case loading
    case empty
    case error(APIError)
    case success(Value)

    var errorMessage: String? {
        if case let .error(error) = self { return error.message }
        return nil
    }

    var requestId: String? {
        if case let .error(error) = self { return error.requestId }
        return nil
    }
}

extension ViewState {
    /// Empty list means the empty state, not an empty success.
    static func from<Item>(_ items: [Item]) -> ViewState<[Item]> {
        items.isEmpty ? .empty : .success(items)
    }
}
