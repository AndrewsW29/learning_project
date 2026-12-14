import Foundation
@testable import GymApp

/// A transport that returns queued responses and records what was sent.
final class StubTransport: HTTPTransport {
    enum Reply {
        case response(status: Int, body: String, headers: [String: String])
        case failure(Error)
    }

    private(set) var requests: [URLRequest] = []
    var replies: [Reply]

    init(_ replies: [Reply]) { self.replies = replies }

    func data(for request: URLRequest) async throws -> (Data, HTTPURLResponse) {
        requests.append(request)
        guard !replies.isEmpty else { throw URLError(.badServerResponse) }
        switch replies.removeFirst() {
        case let .failure(error):
            throw error
        case let .response(status, body, headers):
            let url = request.url ?? URL(fileURLWithPath: "/")
            let response = HTTPURLResponse(url: url, statusCode: status, httpVersion: nil, headerFields: headers)!
            return (Data(body.utf8), response)
        }
    }
}

extension StubTransport.Reply {
    static func ok(_ body: String = "{}", status: Int = 200, headers: [String: String] = [:]) -> StubTransport.Reply {
        .response(status: status, body: body, headers: headers)
    }
}
