import Foundation

protocol HTTPTransport {
    func data(for request: URLRequest) async throws -> (Data, HTTPURLResponse)
}

extension URLSession: HTTPTransport {
    func data(for request: URLRequest) async throws -> (Data, HTTPURLResponse) {
        let (data, response) = try await self.data(for: request, delegate: nil)
        guard let http = response as? HTTPURLResponse else { throw URLError(.badServerResponse) }
        return (data, http)
    }
}

struct APIRequest {
    let method: String
    let path: String
    var query: [String: String] = [:]
    var body: Data?

    static func get(_ path: String, query: [String: String] = [:]) -> APIRequest {
        APIRequest(method: "GET", path: path, query: query)
    }

    static func put(_ path: String, body: Data) -> APIRequest {
        APIRequest(method: "PUT", path: path, body: body)
    }

    static func patch(_ path: String, body: Data) -> APIRequest {
        APIRequest(method: "PATCH", path: path, body: body)
    }

    static func post(_ path: String, body: Data? = nil) -> APIRequest {
        APIRequest(method: "POST", path: path, body: body)
    }
}

/// Talks to the backend: adds the token, maps failures to `APIError`, retries a 429 on its own.
final class APIClient {
    private let baseURL: URL
    private let transport: HTTPTransport
    private let tokenProvider: () -> String?
    private let sleep: (TimeInterval) async -> Void
    private let onUnauthorized: () -> Void
    private let maxRateLimitRetries = 2
    private let defaultRetrySeconds: TimeInterval = 1

    private lazy var decoder: JSONDecoder = {
        let decoder = JSONDecoder()
        decoder.keyDecodingStrategy = .convertFromSnakeCase
        return decoder
    }()

    init(baseURL: URL, transport: HTTPTransport = URLSession.shared,
         tokenProvider: @escaping () -> String?,
         sleep: @escaping (TimeInterval) async -> Void = APIClient.defaultSleep,
         onUnauthorized: @escaping () -> Void = {}) {
        self.baseURL = baseURL
        self.transport = transport
        self.tokenProvider = tokenProvider
        self.sleep = sleep
        self.onUnauthorized = onUnauthorized
    }

    static func defaultSleep(_ seconds: TimeInterval) async {
        try? await Task.sleep(nanoseconds: UInt64(seconds * 1_000_000_000))
    }

    func send<T: Decodable>(_ request: APIRequest) async throws -> T {
        let data = try await sendData(request)
        do {
            return try decoder.decode(T.self, from: data)
        } catch {
            throw APIError.unknown
        }
    }

    @discardableResult
    func sendData(_ request: APIRequest) async throws -> Data {
        var attempt = 0
        while true {
            let (data, response) = try await perform(request)
            if (200 ..< 300).contains(response.statusCode) { return data }
            if response.statusCode == 429, attempt < maxRateLimitRetries {
                attempt += 1
                await sleep(retryAfter(response))
                continue
            }
            let error = map(status: response.statusCode, data: data, response: response)
            if error == .unauthorized { onUnauthorized() }
            throw error
        }
    }

    private func perform(_ request: APIRequest) async throws -> (Data, HTTPURLResponse) {
        do {
            return try await transport.data(for: urlRequest(request))
        } catch is URLError {
            throw APIError.network
        }
    }

    private func urlRequest(_ request: APIRequest) -> URLRequest {
        let url = baseURL.appendingPathComponent(request.path)
        var components = URLComponents(url: url, resolvingAgainstBaseURL: false)!
        if !request.query.isEmpty {
            components.queryItems = request.query.sorted { $0.key < $1.key }
                .map { URLQueryItem(name: $0.key, value: $0.value) }
        }
        var urlRequest = URLRequest(url: components.url!)
        urlRequest.httpMethod = request.method
        urlRequest.httpBody = request.body
        urlRequest.setValue("application/json", forHTTPHeaderField: "Accept")
        if request.body != nil { urlRequest.setValue("application/json", forHTTPHeaderField: "Content-Type") }
        if let token = tokenProvider() { urlRequest.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization") }
        return urlRequest
    }

    private func retryAfter(_ response: HTTPURLResponse) -> TimeInterval {
        let seconds = response.value(forHTTPHeaderField: "Retry-After").flatMap(TimeInterval.init) ?? 0
        return seconds > 0 ? seconds : defaultRetrySeconds
    }

    private func map(status: Int, data: Data, response: HTTPURLResponse) -> APIError {
        let problem = try? decoder.decode(Problem.self, from: data)
        switch status {
        case 401: return .unauthorized
        case 403: return .forbidden
        case 404: return .notFound
        case 409: return .conflict(detail: problem?.detail)
        case 429: return .rateLimited(retryAfter: retryAfter(response))
        case 502, 503, 504: return .unavailable
        case 400, 422:
            return .validation(detail: problem?.detail ?? "Check the highlighted fields and try again.",
                               fields: problem?.errors ?? [])
        case 500...: return .server(requestId: problem?.requestId)
        default: return .unknown
        }
    }
}
