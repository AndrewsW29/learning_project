import BankCore
import SwiftUI

struct MovementListView: View {
    let environment: AppEnvironment
    @State private var viewModel: ListViewModel<MovementDTO>
    @State private var showingForm = false

    init(environment: AppEnvironment) {
        self.environment = environment
        let repository = environment.movements
        _viewModel = State(initialValue: ListViewModel { try await repository.list() })
    }

    var body: some View {
        StatefulList(
            state: viewModel.state,
            emptyActionTitle: "movements.new",
            onEmptyAction: { showingForm = true },
            retry: { Task { await viewModel.load() } }
        ) { items in
            List(items, id: \.id) { movement in
                NavigationLink {
                    MovementDetailView(environment: environment, movement: movement, onChange: { Task { await viewModel.load() } })
                } label: { MovementRow(movement: movement) }
            }
        }
        .navigationTitle("movements.title")
        .toolbar {
            Button { showingForm = true } label: { Label("movements.new", systemImage: "plus") }
                .accessibilityIdentifier("movements.add")
        }
        .sheet(isPresented: $showingForm) {
            NavigationStack {
                MovementFormView(environment: environment, movement: nil) {
                    showingForm = false
                    Task { await viewModel.load() }
                }
            }
        }
        .task { await viewModel.load() }
        .refreshable { await viewModel.load() }
    }
}

struct MovementRow: View {
    let movement: MovementDTO

    var body: some View {
        HStack {
            VStack(alignment: .leading) {
                Text(movement.movementType).font(.headline)
                Text(movement.receiverAccount).font(.subheadline).foregroundStyle(.secondary)
            }
            Spacer()
            Text((movement.transferAmount ?? 0).formatted(.number.precision(.fractionLength(2))))
        }
        .frame(minHeight: Tokens.minTarget)
    }
}
