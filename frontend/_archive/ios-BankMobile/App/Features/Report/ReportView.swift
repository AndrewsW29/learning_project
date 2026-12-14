import BankCore
import SwiftUI

struct ReportView: View {
    @State private var viewModel: ReportViewModel

    init(environment: AppEnvironment) {
        _viewModel = State(initialValue: ReportViewModel(repository: environment.movements))
    }

    var body: some View {
        @Bindable var vm = viewModel
        VStack {
            Form {
                DatePicker("report.from", selection: $vm.startDate, displayedComponents: .date)
                DatePicker("report.to", selection: $vm.endDate, displayedComponents: .date)
                if let error = vm.rangeError { Text(error).font(.caption).foregroundStyle(Tokens.Palette.danger) }
                Button("report.run") { Task { await vm.run() } }
                    .frame(minHeight: Tokens.minTarget)
                    .accessibilityIdentifier("report.run")
            }
            .frame(maxHeight: 260)
            switch vm.state {
            case .loading: SkeletonView(rows: 4)
            case .empty: EmptyStateView(title: "report.empty")
            case let .error(error): ErrorStateView(error: error) { Task { await vm.run() } }
            case let .success(items): List(items, id: \.id) { MovementRow(movement: $0) }
            }
        }
        .navigationTitle("report.title")
    }
}
