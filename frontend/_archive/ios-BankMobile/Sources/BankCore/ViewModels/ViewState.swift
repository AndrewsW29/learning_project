import Foundation

/// Errors surfaced to the UI. Messages from the backend (`mensaje`) travel in `.validation`.
public enum UIError: Error, Equatable, Sendable {
    case network
    case serviceUnavailable
    case validation(String)
    case unknown(String)
}

/// The four states every screen must render (spec FR-005).
public enum ViewState<Value: Sendable>: Sendable {
    case loading
    case empty
    case error(UIError)
    case success(Value)
}

extension ViewState: Equatable where Value: Equatable {}

/// Maps a loaded list to `.empty` or `.success`.
public func listState<Element: Sendable>(_ items: [Element]) -> ViewState<[Element]> {
    items.isEmpty ? .empty : .success(items)
}
