import Foundation
import Observation

/// Loads a list and exposes the four screen states (loading, empty, error, success).
@MainActor
@Observable
public final class ListViewModel<Item: Sendable> {
    public private(set) var state: ViewState<[Item]> = .loading
    private let loader: @Sendable () async throws -> [Item]

    public init(loader: @escaping @Sendable () async throws -> [Item]) {
        self.loader = loader
    }

    public func load() async {
        state = .loading
        do {
            state = listState(try await loader())
        } catch let error as UIError {
            state = .error(error)
        } catch {
            state = .error(.unknown(error.localizedDescription))
        }
    }
}
