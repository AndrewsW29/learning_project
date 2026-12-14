import BankCore
import SwiftUI

struct MovementFormView: View {
    @State private var viewModel: MovementFormViewModel
    @State private var accounts: ViewState<[AccountDTO]> = .loading
    private let environment: AppEnvironment
    let onSaved: () -> Void
    @Environment(\.dismiss) private var dismiss

    init(environment: AppEnvironment, movement: MovementDTO?, onSaved: @escaping () -> Void) {
        self.environment = environment
        _viewModel = State(initialValue: MovementFormViewModel(repository: environment.movements, editing: movement))
        self.onSaved = onSaved
    }

    var body: some View {
        @Bindable var vm = viewModel
        Form {
            Section {
                switch accounts {
                case .loading: ProgressView()
                case .empty: Text("state.empty.title")
                case let .error(error): ErrorStateView(error: error) { Task { await loadAccounts() } }
                case let .success(items):
                    Picker("field.accountNumber", selection: Binding(
                        get: { vm.account?.id ?? 0 },
                        set: { id in vm.account = items.first { $0.id == id } }
                    )) {
                        Text("—").tag(Int64(0))
                        ForEach(items, id: \.id) { Text($0.accountNumber).tag($0.id ?? 0) }
                    }
                    .frame(minHeight: Tokens.minTarget)
                }
                if let error = vm.accountError { Text(error).font(.caption).foregroundStyle(Tokens.Palette.danger) }
            }
            ChoiceField(label: "field.movementType", options: MovementType.allCases.map(\.rawValue), selection: $vm.movementType,
                        error: vm.errors[.movementType], onBlur: { vm.blur(.movementType) })
            ValidatedField(label: "field.receiverAccount", text: $vm.receiverAccount, error: vm.errors[.receiverAccount],
                           onBlur: { vm.blur(.receiverAccount) }, onChange: { vm.didChange(.receiverAccount) })
            ChoiceField(label: "field.receiverType", options: AccountType.allCases.map(\.rawValue), selection: $vm.receiverAccountType,
                        error: vm.errors[.receiverAccountType], onBlur: { vm.blur(.receiverAccountType) })
            ValidatedField(label: "field.amount", text: $vm.amount, error: vm.errors[.amount], keyboard: .decimalPad,
                           onBlur: { vm.blur(.amount) }, onChange: { vm.didChange(.amount) })
            DatePicker("field.date", selection: $vm.transferDate)
            if let error = vm.submissionError {
                Text(String(describing: error)).foregroundStyle(Tokens.Palette.danger)
            }
        }
        .navigationTitle("movements.new")
        .toolbar {
            ToolbarItem(placement: .cancellationAction) { Button("common.cancel") { dismiss() } }
            ToolbarItem(placement: .confirmationAction) {
                Button("common.save") { Task { await vm.submit() } }
                    .disabled(vm.isSubmitting)
                    .accessibilityIdentifier("movement.save")
            }
        }
        .onChange(of: vm.savedMovement) { _, saved in if saved != nil { onSaved() } }
        .task { await loadAccounts() }
    }

    private func loadAccounts() async {
        accounts = .loading
        do { accounts = listState(try await environment.accounts.list()) }
        catch let error as UIError { accounts = .error(error) }
        catch { accounts = .error(.unknown(error.localizedDescription)) }
    }
}
