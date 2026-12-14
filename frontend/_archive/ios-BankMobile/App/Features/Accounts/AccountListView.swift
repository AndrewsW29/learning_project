import BankCore
import SwiftUI

struct AccountListView: View {
    let environment: AppEnvironment
    @State private var viewModel: ListViewModel<AccountDTO>
    @State private var showingForm = false

    init(environment: AppEnvironment) {
        self.environment = environment
        let repository = environment.accounts
        _viewModel = State(initialValue: ListViewModel { try await repository.list() })
    }

    var body: some View {
        StatefulList(
            state: viewModel.state,
            emptyActionTitle: "accounts.new",
            onEmptyAction: { showingForm = true },
            retry: { Task { await viewModel.load() } }
        ) { items in
            List(items, id: \.id) { account in
                NavigationLink {
                    AccountDetailsView(environment: environment, account: account, onChange: { Task { await viewModel.load() } })
                } label: {
                    HStack {
                        VStack(alignment: .leading) {
                            Text(account.accountNumber).font(.headline)
                            Text(account.accountType).font(.subheadline).foregroundStyle(.secondary)
                        }
                        Spacer()
                        Text(account.initialBalance ?? 0, format: .number.precision(.fractionLength(2)))
                    }
                    .frame(minHeight: Tokens.minTarget)
                }
            }
        }
        .navigationTitle("accounts.title")
        .toolbar {
            Button { showingForm = true } label: { Label("accounts.new", systemImage: "plus") }
                .accessibilityIdentifier("accounts.add")
        }
        .sheet(isPresented: $showingForm) {
            NavigationStack {
                AccountFormView(environment: environment, account: nil) {
                    showingForm = false
                    Task { await viewModel.load() }
                }
            }
        }
        .task { await viewModel.load() }
        .refreshable { await viewModel.load() }
    }
}
