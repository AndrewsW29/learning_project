import Foundation

/// Who is signed in right now, read from the stored access token.
final class AuthSession: ObservableObject {
    private let store: TokenStore

    init(store: TokenStore) { self.store = store }

    private var token: AccessToken? { store.load().flatMap(AccessToken.init(raw:)) }

    var isSignedIn: Bool { token.map { !$0.isExpired(now: Date()) } ?? false }
    var accessToken: String? { isSignedIn ? token?.raw : nil }
    var roles: [String] { token?.roles ?? [] }
    var gymIds: [String] { token?.gymIds ?? [] }

    /// The gym the app works in. For now the first of the person; a gym picker comes with multi-gym support.
    var activeGymId: String? { gymIds.first }

    func signOut() {
        store.clear()
        objectWillChange.send()
    }
}
