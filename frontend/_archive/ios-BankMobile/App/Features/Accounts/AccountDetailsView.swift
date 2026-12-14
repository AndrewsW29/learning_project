import BankCore
import SwiftUI

/// Account details: owner, type, balance, status and the 10 most recent movements (newest first).
struct AccountDetailsView: View {
    let environment: AppEnvironment
    let account: AccountDTO
    let onChange: () -> Void
    @State private var movements: ViewState<[MovementDTO]> = .loading
    @State private var confirmingDelete = false
    @State private var showingEdit = false
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        List {
            Section {
                row("field.accountNumber", account.accountNumber)
                row("field.accountType", account.accountType)
                row("accounts.balance", (account.initialBalance ?? 0).formatted(.number.precision(.fractionLength(2))))
                row("field.clientId", account.clientNationalId.map(String.init) ?? "—")
                HStack { Text("field.active"); Spacer(); StatusChip(isActive: account.status ?? false) }
            }
            Section("accounts.recent") {
                switch movements {
                case .loading: ProgressView().accessibilityLabel(Text("state.loading"))
                case .empty: Text("state.empty.title").foregroundStyle(.secondary)
                case let .error(error): ErrorStateView(error: error) { Task { await loadMovements() } }
                case let .success(items):
                    ForEach(items, id: \.id) { movement in
                        HStack {
                            Text(movement.movementType)
                            Spacer()
                            Text((movement.transferAmount ?? 0).formatted(.number.precision(.fractionLength(2))))
                        }
                    }
                }
            }
        }
        .navigationTitle(account.accountNumber)
        .toolbar {
            Button("common.edit") { showingEdit = true }
            Button("common.delete", role: .destructive) { confirmingDelete = true }
        }
        .confirmDelete(
            isPresented: $confirmingDelete,
            title: "accounts.delete.title",
            message: String(localized: "accounts.delete.message \(account.accountNumber)")
        ) {
            Task {
                if (try? await environment.accounts.delete(id: account.id ?? 0)) != nil { onChange(); dismiss() }
            }
        }
        .sheet(isPresented: $showingEdit) {
            NavigationStack {
                AccountFormView(environment: environment, account: account) {
                    showingEdit = false; onChange(); dismiss()
                }
            }
        }
        .task { await loadMovements() }
    }

    private func loadMovements() async {
        movements = .loading
        do {
            let all = try await environment.movements.list()
            let own = all.filter { $0.account?.id == account.id }
                .sorted { ($0.transferDate ?? .distantPast) > ($1.transferDate ?? .distantPast) }
            movements = listState(Array(own.prefix(10)))
        } catch let error as UIError {
            movements = .error(error)
        } catch {
            movements = .error(.unknown(error.localizedDescription))
        }
    }

    private func row(_ label: LocalizedStringKey, _ value: String) -> some View {
        HStack { Text(label).foregroundStyle(.secondary); Spacer(); Text(value) }
            .accessibilityElement(children: .combine)
    }
}
