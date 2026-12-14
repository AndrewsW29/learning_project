import BankCore
import SwiftUI

struct ClientListView: View {
    let environment: AppEnvironment
    @State private var viewModel: ListViewModel<ClientDTO>
    @State private var search = ""
    @State private var showingForm = false

    init(environment: AppEnvironment) {
        self.environment = environment
        let repository = environment.clients
        _viewModel = State(initialValue: ListViewModel { try await repository.list() })
    }

    private func filtered(_ items: [ClientDTO]) -> [ClientDTO] {
        search.isEmpty ? items : items.filter { $0.person?.nationalId.contains(search) == true }
    }

    var body: some View {
        StatefulList(
            state: viewModel.state,
            emptyActionTitle: "clients.new",
            onEmptyAction: { showingForm = true },
            retry: { Task { await viewModel.load() } }
        ) { items in
            List(filtered(items), id: \.id) { client in
                NavigationLink {
                    ClientDetailView(environment: environment, client: client, onChange: { Task { await viewModel.load() } })
                } label: {
                    VStack(alignment: .leading) {
                        Text(client.person?.name ?? "—").font(.headline)
                        Text(client.person?.nationalId ?? "").font(.subheadline).foregroundStyle(.secondary)
                    }
                    .frame(minHeight: Tokens.minTarget, alignment: .leading)
                }
            }
            .searchable(text: $search, prompt: Text("clients.search"))
        }
        .navigationTitle("clients.title")
        .toolbar {
            Button { showingForm = true } label: { Label("clients.new", systemImage: "plus") }
                .accessibilityIdentifier("clients.add")
        }
        .sheet(isPresented: $showingForm) {
            NavigationStack {
                ClientFormView(environment: environment, client: nil) {
                    showingForm = false
                    Task { await viewModel.load() }
                }
            }
        }
        .task { await viewModel.load() }
        .refreshable { await viewModel.load() }
    }
}
