import Foundation
#if canImport(FoundationNetworking)
import FoundationNetworking
#endif

public enum HTTPMethod: String, Sendable {
    case get = "GET", post = "POST", put = "PUT", delete = "DELETE"
}

/// Talks to the API gateway only. Maps transport and HTTP failures to `UIError`.
public struct APIClient: Sendable {
    public let baseURL: String
    private let transport: HTTPTransport

    public init(baseURL: String, transport: HTTPTransport) {
        self.baseURL = baseURL.hasSuffix("/") ? String(baseURL.dropLast()) : baseURL
        self.transport = transport
    }

    public func send<T: Decodable & Sendable>(
        _ type: T.Type,
        method: HTTPMethod,
        path: String,
        query: [URLQueryItem] = [],
        body: Data? = nil
    ) async throws -> T {
        guard var components = URLComponents(string: baseURL + path) else {
            throw UIError.unknown("URL inválida")
        }
        if !query.isEmpty { components.queryItems = query }
        guard let url = components.url else { throw UIError.unknown("URL inválida") }

        var request = URLRequest(url: url)
        request.httpMethod = method.rawValue
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        if let body {
            request.httpBody = body
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        }

        let data: Data
        let response: HTTPURLResponse
        do {
            (data, response) = try await transport.send(request)
        } catch let error as URLError {
            throw Self.map(urlError: error)
        } catch let error as UIError {
            throw error
        } catch {
            throw UIError.unknown(error.localizedDescription)
        }

        guard (200..<300).contains(response.statusCode) else {
            throw Self.map(status: response.statusCode, data: data)
        }
        do {
            return try BankJSON.decoder.decode(T.self, from: data)
        } catch {
            throw UIError.unknown("Respuesta inesperada del servidor")
        }
    }

    static func map(urlError: URLError) -> UIError {
        switch urlError.code {
        case .notConnectedToInternet, .networkConnectionLost, .timedOut,
             .cannotConnectToHost, .cannotFindHost, .dnsLookupFailed:
            return .network
        default:
            return .unknown(urlError.localizedDescription)
        }
    }

    static func map(status: Int, data: Data) -> UIError {
        switch status {
        case 502, 503, 504:
            return .serviceUnavailable
        case 400..<500:
            return .validation(Self.message(from: data) ?? "Solicitud no válida")
        default:
            return .unknown(Self.message(from: data) ?? "Error del servidor (\(status))")
        }
    }

    private static func message(from data: Data) -> String? {
        guard let object = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return nil }
        return (object["mensaje"] as? String) ?? (object["message"] as? String)
    }
}
