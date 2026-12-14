import BankCore
import SwiftUI

struct AccountFormView: View {
    @State private var viewModel: AccountFormViewModel
    let onSaved: () -> Void
    @Environment(\.dismiss) private var dismiss

    init(environment: AppEnvironment, account: AccountDTO?, onSaved: @escaping () -> Void) {
        _viewModel = State(initialValue: AccountFormViewModel(repository: environment.accounts, editing: account))
        self.onSaved = onSaved
    }

    var body: some View {
        @Bindable var vm = viewModel
        Form {
            ValidatedField(label: "field.accountNumber", text: $vm.accountNumber, error: vm.errors[.accountNumber],
                           onBlur: { vm.blur(.accountNumber) }, onChange: { vm.didChange(.accountNumber) })
            ChoiceField(label: "field.accountType", options: AccountType.allCases.map(\.rawValue), selection: $vm.accountType,
                        error: vm.errors[.accountType], onBlur: { vm.blur(.accountType) })
            ValidatedField(label: "field.initialBalance", text: $vm.initialBalance, error: vm.errors[.initialBalance],
                           keyboard: .decimalPad, onBlur: { vm.blur(.initialBalance) }, onChange: { vm.didChange(.initialBalance) })
            ValidatedField(label: "field.clientId", text: $vm.clientNationalId, error: vm.errors[.clientNationalId],
                           keyboard: .numberPad, onBlur: { vm.blur(.clientNationalId) }, onChange: { vm.didChange(.clientNationalId) })
            Toggle("field.active", isOn: $vm.isActive).frame(minHeight: Tokens.minTarget)
            if let error = vm.submissionError {
                Text(String(describing: error)).foregroundStyle(Tokens.Palette.danger)
            }
        }
        .navigationTitle("accounts.new")
        .toolbar {
            ToolbarItem(placement: .cancellationAction) { Button("common.cancel") { dismiss() } }
            ToolbarItem(placement: .confirmationAction) {
                Button("common.save") { Task { await vm.submit() } }
                    .disabled(vm.isSubmitting)
                    .accessibilityIdentifier("account.save")
            }
        }
        .onChange(of: vm.savedAccount) { _, saved in if saved != nil { onSaved() } }
    }
}
