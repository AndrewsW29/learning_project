import Foundation
#if canImport(FoundationNetworking)
import FoundationNetworking
#endif
@testable import BankCore

/// In-memory transport: returns queued responses and records requests.
final class StubTransport: HTTPTransport, @unchecked Sendable {
    enum Reply { case response(status: Int, body: String), failure(Error) }

    private let lock = NSLock()
    private var replies: [Reply]
    private(set) var requests: [URLRequest] = []

    init(_ replies: [Reply]) { self.replies = replies }

    func send(_ request: URLRequest) async throws -> (Data, HTTPURLResponse) {
        lock.lock()
        requests.append(request)
        let reply = replies.isEmpty ? .response(status: 200, body: "{}") : replies.removeFirst()
        lock.unlock()
        switch reply {
        case let .failure(error):
            throw error
        case let .response(status, body):
            let response = HTTPURLResponse(url: request.url!, statusCode: status, httpVersion: nil, headerFields: nil)!
            return (Data(body.utf8), response)
        }
    }
}

func makeAPI(_ replies: [StubTransport.Reply]) -> (APIClient, StubTransport) {
    let transport = StubTransport(replies)
    return (APIClient(baseURL: "http://gateway:89", transport: transport), transport)
}

let clientJSON = """
{"id":1,"persona":{"id":1,"nombre":"Jose Lema","genero":"Masculino","edad":30,
"identificacion":"1234","direccion":"Otavalo","telefono":"098254785"},
"contraseña":"1234","estado":"true"}
"""

let accountJSON = """
{"id":7,"identificacion_cliente":1234,"numero_cuenta":"478758","tipo_cuenta":"Ahorro",
"saldo_inicial":2000.0,"estado":"true"}
"""

let movementJSON = """
{"id":9,"cuenta":\(accountJSON),"tipo_movimiento":"Transferencia","cuenta_receptora":"225487",
"tipo_cuenta_receptora":"Corriente","valor":150.5,"fecha_transferencia":"2026-01-15 10:30:00"}
"""
