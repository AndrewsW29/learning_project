import Foundation
import Observation

/// Movement report for a date range (`/api/movimientos/reporte`).
@MainActor
@Observable
public final class ReportViewModel {
    public var startDate: Date
    public var endDate: Date
    public private(set) var state: ViewState<[MovementDTO]> = .empty
    public private(set) var rangeError: String?

    private let repository: MovementRepository

    public init(repository: MovementRepository, startDate: Date = Date(), endDate: Date = Date()) {
        self.repository = repository
        self.startDate = startDate
        self.endDate = endDate
    }

    public func run() async {
        guard startDate <= endDate else {
            rangeError = "La fecha inicial no puede ser posterior a la final."
            return
        }
        rangeError = nil
        state = .loading
        do {
            state = listState(try await repository.report(from: startDate, to: endDate))
        } catch let error as UIError {
            state = .error(error)
        } catch {
            state = .error(.unknown(error.localizedDescription))
        }
    }
}
