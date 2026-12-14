import XCTest
@testable import BankCore

private struct FailingClientRepository: ClientRepository {
    let error: UIError
    func list() async throws -> [ClientDTO] { throw error }
    func find(nationalId: String) async throws -> ClientDTO { throw error }
    func get(id: Int64) async throws -> ClientDTO { throw error }
    func create(_ client: ClientDTO) async throws -> ClientDTO { throw error }
    func update(id: Int64, _ client: ClientDTO) async throws -> ClientDTO { throw error }
    func delete(id: Int64) async throws -> ResponseDTO { throw error }
}

@MainActor
final class ListViewModelTests: XCTestCase {
    func testLoadSuccess() async {
        let viewModel = ListViewModel<Int> { [1, 2, 3] }
        await viewModel.load()
        XCTAssertEqual(viewModel.state, .success([1, 2, 3]))
    }

    func testLoadEmpty() async {
        let viewModel = ListViewModel<Int> { [] }
        await viewModel.load()
        XCTAssertEqual(viewModel.state, .empty)
    }

    func testOfflineShowsNetworkError() async {
        let viewModel = ListViewModel<Int> { throw UIError.network }
        await viewModel.load()
        XCTAssertEqual(viewModel.state, .error(.network))
    }

    func testServiceUnavailableThenRetrySucceeds() async {
        let attempts = Counter()
        let viewModel = ListViewModel<Int> {
            if await attempts.next() == 1 { throw UIError.serviceUnavailable }
            return [42]
        }
        await viewModel.load()
        XCTAssertEqual(viewModel.state, .error(.serviceUnavailable))
        await viewModel.load() // Retry
        XCTAssertEqual(viewModel.state, .success([42]))
    }
}

private actor Counter {
    private var value = 0
    func next() -> Int { value += 1; return value }
}

@MainActor
final class ClientFormViewModelTests: XCTestCase {
    private func makeViewModel(_ replies: [StubTransport.Reply] = []) -> (ClientFormViewModel, StubTransport) {
        let (api, transport) = makeAPI(replies)
        return (ClientFormViewModel(repository: RemoteClientRepository(api: api)), transport)
    }

    func testErrorAppearsOnBlurNotBefore() {
        let (viewModel, _) = makeViewModel()
        XCTAssertNil(viewModel.errors[.name])
        viewModel.name = "a"
        viewModel.blur(.name)
        XCTAssertNotNil(viewModel.errors[.name])
    }

    func testErrorClearsAsSoonAsValueIsValid() {
        let (viewModel, _) = makeViewModel()
        viewModel.name = "a"
        viewModel.blur(.name)
        viewModel.name = "ab"
        viewModel.didChange(.name)
        XCTAssertNil(viewModel.errors[.name])
    }

    func testDidChangeDoesNotCreateErrorBeforeBlur() {
        let (viewModel, _) = makeViewModel()
        viewModel.name = "a"
        viewModel.didChange(.name)
        XCTAssertNil(viewModel.errors[.name])
    }

    func testSubmitInvalidDoesNotCallBackend() async {
        let (viewModel, transport) = makeViewModel()
        await viewModel.submit()
        XCTAssertEqual(viewModel.errors.count, ClientField.allCases.count)
        XCTAssertTrue(transport.requests.isEmpty)
    }

    private func fill(_ viewModel: ClientFormViewModel) {
        viewModel.name = "Jose Lema"; viewModel.gender = "Masculino"; viewModel.age = "30"
        viewModel.nationalId = "1234"; viewModel.address = "Otavalo"; viewModel.telephone = "098254785"
        viewModel.password = "1234"
    }

    func testSubmitValidCreatesClient() async {
        let (viewModel, transport) = makeViewModel([.response(status: 200, body: clientJSON)])
        fill(viewModel)
        await viewModel.submit()
        XCTAssertNotNil(viewModel.savedClient)
        XCTAssertNil(viewModel.submissionError)
        XCTAssertEqual(transport.requests.first?.httpMethod, "POST")
    }

    func testSubmitSurfacesBackendError() async {
        let (viewModel, _) = makeViewModel([.response(status: 400, body: #"{"mensaje":"Cliente ya existe"}"#)])
        fill(viewModel)
        await viewModel.submit()
        XCTAssertEqual(viewModel.submissionError, .validation("Cliente ya existe"))
        XCTAssertNil(viewModel.savedClient)
    }

    func testEditingUsesPut() async throws {
        let client = try BankJSON.decoder.decode(ClientDTO.self, from: Data(clientJSON.utf8))
        let (api, transport) = makeAPI([.response(status: 200, body: clientJSON)])
        let viewModel = ClientFormViewModel(repository: RemoteClientRepository(api: api), editing: client)
        await viewModel.submit()
        XCTAssertEqual(transport.requests.first?.httpMethod, "PUT")
        XCTAssertEqual(transport.requests.first?.url?.path, "/api/clientes/1")
    }

    func testRepositoryFailureIsReported() async {
        let viewModel = ClientFormViewModel(repository: FailingClientRepository(error: .network))
        fill(viewModel)
        await viewModel.submit()
        XCTAssertEqual(viewModel.submissionError, .network)
    }
}

@MainActor
final class AccountFormViewModelTests: XCTestCase {
    func testValidationAndSubmit() async {
        let (api, transport) = makeAPI([.response(status: 200, body: accountJSON)])
        let viewModel = AccountFormViewModel(repository: RemoteAccountRepository(api: api))
        await viewModel.submit()
        XCTAssertEqual(viewModel.errors.count, AccountField.allCases.count)
        XCTAssertTrue(transport.requests.isEmpty)

        viewModel.accountNumber = "478758"; viewModel.accountType = "Ahorro"
        viewModel.initialBalance = "2000"; viewModel.clientNationalId = "1234"
        await viewModel.submit()
        XCTAssertNotNil(viewModel.savedAccount)
        XCTAssertEqual(transport.requests.first?.httpMethod, "POST")
    }

    func testRejectsAccountTypeOutsideValueSet() {
        let (api, _) = makeAPI([])
        let viewModel = AccountFormViewModel(repository: RemoteAccountRepository(api: api))
        viewModel.accountType = "Plazo"
        viewModel.blur(.accountType)
        XCTAssertNotNil(viewModel.errors[.accountType])
    }
}

@MainActor
final class MovementFormViewModelTests: XCTestCase {
    func testRequiresSourceAccount() async {
        let (api, transport) = makeAPI([])
        let viewModel = MovementFormViewModel(repository: RemoteMovementRepository(api: api))
        await viewModel.submit()
        XCTAssertNotNil(viewModel.accountError)
        XCTAssertTrue(transport.requests.isEmpty)
    }

    func testSubmitValidMovement() async throws {
        let (api, transport) = makeAPI([.response(status: 200, body: movementJSON)])
        let viewModel = MovementFormViewModel(repository: RemoteMovementRepository(api: api))
        viewModel.account = try BankJSON.decoder.decode(AccountDTO.self, from: Data(accountJSON.utf8))
        viewModel.movementType = "Transferencia"
        viewModel.receiverAccount = "225487"
        viewModel.receiverAccountType = "Corriente"
        viewModel.amount = "150,5"
        await viewModel.submit()
        XCTAssertNotNil(viewModel.savedMovement)
        let body = try XCTUnwrap(transport.requests.first?.httpBody)
        let object = try XCTUnwrap(JSONSerialization.jsonObject(with: body) as? [String: Any])
        XCTAssertEqual(object["valor"] as? Double, 150.5)
        XCTAssertNotNil(object["fecha_transferencia"] as? String)
    }
}

@MainActor
final class ReportViewModelTests: XCTestCase {
    func testRejectsInvertedRange() async {
        let (api, transport) = makeAPI([])
        let viewModel = ReportViewModel(repository: RemoteMovementRepository(api: api),
                                        startDate: Date(timeIntervalSince1970: 2_000_000),
                                        endDate: Date(timeIntervalSince1970: 1_000_000))
        await viewModel.run()
        XCTAssertNotNil(viewModel.rangeError)
        XCTAssertTrue(transport.requests.isEmpty)
    }

    func testEmptyResultShowsEmptyState() async {
        let (api, _) = makeAPI([.response(status: 200, body: "[]")])
        let viewModel = ReportViewModel(repository: RemoteMovementRepository(api: api))
        await viewModel.run()
        XCTAssertEqual(viewModel.state, .empty)
    }

    func testResultShowsMovements() async {
        let (api, _) = makeAPI([.response(status: 200, body: "[\(movementJSON)]")])
        let viewModel = ReportViewModel(repository: RemoteMovementRepository(api: api))
        await viewModel.run()
        guard case let .success(items) = viewModel.state else { return XCTFail("expected success") }
        XCTAssertEqual(items.count, 1)
    }
}
