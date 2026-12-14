import Foundation

struct FieldError: Decodable, Equatable {
    let field: String
    let code: String?
    let message: String
}

/// Everything that can go wrong with a call, in plain words for the person using the app.
enum APIError: Error, Equatable {
    case network
    case unavailable
    case unauthorized
    case forbidden
    case notFound
    case conflict(detail: String?)
    case validation(detail: String, fields: [FieldError])
    case rateLimited(retryAfter: TimeInterval)
    case server(requestId: String?)
    case unknown

    var message: String {
        switch self {
        case .network: return "No connection. Check your network and try again."
        case .unavailable: return "The service is not available right now. Try again in a moment."
        case .unauthorized: return "Sign in again to continue."
        case .forbidden: return "You are not allowed to do this."
        case .notFound: return "We could not find that."
        case let .conflict(detail): return detail ?? "This already exists or has changed. Refresh and try again."
        case let .validation(detail, _): return detail
        case .rateLimited: return "Too many requests, try again in a moment"
        case .server: return "Something went wrong. Try again."
        case .unknown: return "Unexpected error. Try again."
        }
    }

    /// Quote this when contacting support.
    var requestId: String? {
        if case let .server(id) = self { return id }
        return nil
    }
}

/// RFC 9457 body returned by the API (see docs/swagger/openapi.yaml, schema Problem).
struct Problem: Decodable {
    let type: String
    let title: String
    let status: Int
    let detail: String?
    let requestId: String?
    let errors: [FieldError]?
}
