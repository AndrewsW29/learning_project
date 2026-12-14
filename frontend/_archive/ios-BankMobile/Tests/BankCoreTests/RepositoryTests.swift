import XCTest
@testable import BankCore

final class RepositoryTests: XCTestCase {
    func testClientRepositoryEndpoints() async throws {
        let (api, transport) = makeAPI([
            .response(status: 200, body: "[\(clientJSON)]"),
            .response(status: 200, body: clientJSON),
            .response(status: 200, body: clientJSON),
            .response(status: 200, body: #"{"id":1,"mensaje":"ok"}"#)
        ])
        let repository = RemoteClientRepository(api: api)
        _ = try await repository.list()
        _ = try await repository.find(nationalId: "1234")
        _ = try await repository.get(id: 1)
        _ = try await repository.delete(id: 1)
        let urls = transport.requests.map { $0.url!.absoluteString }
        XCTAssertEqual(urls, [
            "http://gateway:89/api/clientes",
            "http://gateway:89/api/clientes/?identificacion=1234",
            "http://gateway:89/api/clientes/1",
            "http://gateway:89/api/clientes/1"
        ])
        XCTAssertEqual(transport.requests.last?.httpMethod, "DELETE")
    }

    func testClientCreateSendsPostWithJSONBody() async throws {
        let (api, transport) = makeAPI([.response(status: 200, body: clientJSON)])
        let dto = ClientDTO(person: PersonDTO(name: "Ana", gender: "Femenino", age: 20,
                                              nationalId: "55", address: "Quito", telephone: "099"),
                            password: "12", status: true)
        _ = try await RemoteClientRepository(api: api).create(dto)
        let request = try XCTUnwrap(transport.requests.first)
        XCTAssertEqual(request.httpMethod, "POST")
        let body = try XCTUnwrap(request.httpBody)
        let object = try XCTUnwrap(JSONSerialization.jsonObject(with: body) as? [String: Any])
        XCTAssertEqual((object["persona"] as? [String: Any])?["nombre"] as? String, "Ana")
        XCTAssertEqual(object["contraseña"] as? String, "12")
    }

    func testAccountRepositoryEndpoints() async throws {
        let (api, transport) = makeAPI([
            .response(status: 200, body: "[\(accountJSON)]"),
            .response(status: 200, body: accountJSON),
            .response(status: 200, body: accountJSON)
        ])
        let repository = RemoteAccountRepository(api: api)
        _ = try await repository.list()
        _ = try await repository.get(id: 7)
        _ = try await repository.update(id: 7, AccountDTO(accountNumber: "1", accountType: "Ahorro"))
        XCTAssertEqual(transport.requests.map { $0.url!.path }, ["/api/cuentas", "/api/cuentas/7", "/api/cuentas/7"])
        XCTAssertEqual(transport.requests.last?.httpMethod, "PUT")
    }

    func testMovementReportUsesDateRangeQuery() async throws {
        let (api, transport) = makeAPI([.response(status: 200, body: "[\(movementJSON)]")])
        let from = BankDate.date(from: "2026-01-01 00:00:00")!
        let to = BankDate.date(from: "2026-01-31 00:00:00")!
        let report = try await RemoteMovementRepository(api: api).report(from: from, to: to)
        XCTAssertEqual(report.count, 1)
        XCTAssertEqual(transport.requests.first?.url?.absoluteString,
                       "http://gateway:89/api/movimientos/reporte?fechaInicio=2026-01-01&fechaFin=2026-01-31")
    }

    func testMovementCrudEndpoints() async throws {
        let (api, transport) = makeAPI([
            .response(status: 200, body: "[\(movementJSON)]"),
            .response(status: 200, body: movementJSON),
            .response(status: 200, body: #"{"id":9,"mensaje":"ok"}"#)
        ])
        let repository = RemoteMovementRepository(api: api)
        _ = try await repository.list()
        _ = try await repository.get(id: 9)
        _ = try await repository.delete(id: 9)
        XCTAssertEqual(transport.requests.map { $0.url!.path }, ["/api/movimientos", "/api/movimientos/9", "/api/movimientos/9"])
    }
}
