import BankCore
import Foundation

struct URLSessionTransport: HTTPTransport {
    private let session: URLSession

    init(session: URLSession = .shared) { self.session = session }

    func send(_ request: URLRequest) async throws -> (Data, HTTPURLResponse) {
        let (data, response) = try await session.data(for: request)
        guard let http = response as? HTTPURLResponse else { throw UIError.unknown("Respuesta no HTTP") }
        return (data, http)
    }
}

/// Deterministic backend used by UI tests (launch argument `-UITEST_STUB`); never used in release flows.
struct UITestTransport: HTTPTransport {
    func send(_ request: URLRequest) async throws -> (Data, HTTPURLResponse) {
        let path = request.url?.path ?? ""
        let method = request.httpMethod ?? "GET"
        if ProcessInfo.processInfo.arguments.contains("-UITEST_OFFLINE") { throw URLError(.notConnectedToInternet) }
        let body: String
        switch (method, path) {
        case ("GET", "/api/clientes"):
            body = #"[{"id":1,"persona":{"id":1,"nombre":"Jose Lema","genero":"Masculino","edad":30,"identificacion":"1234","direccion":"Otavalo","telefono":"098254785"},"contraseña":"1234","estado":"true"}]"#
        case ("GET", "/api/cuentas"):
            body = #"[{"id":7,"identificacion_cliente":1234,"numero_cuenta":"478758","tipo_cuenta":"Ahorro","saldo_inicial":2000.0,"estado":"true"}]"#
        case ("GET", "/api/movimientos"), ("GET", "/api/movimientos/reporte"):
            body = #"[{"id":9,"cuenta":{"id":7,"numero_cuenta":"478758","tipo_cuenta":"Ahorro","saldo_inicial":2000.0,"estado":"true"},"tipo_movimiento":"Transferencia","cuenta_receptora":"225487","tipo_cuenta_receptora":"Corriente","valor":150.5,"fecha_transferencia":"2026-01-15 10:30:00"}]"#
        case ("DELETE", _):
            body = #"{"id":1,"mensaje":"Eliminado correctamente"}"#
        default:
            body = request.httpBody.flatMap { String(data: $0, encoding: .utf8) } ?? "{}"
        }
        let response = HTTPURLResponse(url: request.url!, statusCode: 200, httpVersion: nil, headerFields: nil)!
        return (Data(body.utf8), response)
    }
}
