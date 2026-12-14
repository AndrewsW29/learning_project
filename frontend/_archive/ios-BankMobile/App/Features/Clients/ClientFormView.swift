import BankCore
import SwiftUI

struct ClientFormView: View {
    @State private var viewModel: ClientFormViewModel
    let onSaved: () -> Void
    @Environment(\.dismiss) private var dismiss

    init(environment: AppEnvironment, client: ClientDTO?, onSaved: @escaping () -> Void) {
        _viewModel = State(initialValue: ClientFormViewModel(repository: environment.clients, editing: client))
        self.onSaved = onSaved
    }

    var body: some View {
        @Bindable var vm = viewModel
        Form {
            ValidatedField(label: "field.name", text: $vm.name, error: vm.errors[.name],
                           onBlur: { vm.blur(.name) }, onChange: { vm.didChange(.name) })
            ChoiceField(label: "field.gender", options: Gender.allCases.map(\.rawValue), selection: $vm.gender,
                        error: vm.errors[.gender], onBlur: { vm.blur(.gender) })
            ValidatedField(label: "field.age", text: $vm.age, error: vm.errors[.age], keyboard: .numberPad,
                           onBlur: { vm.blur(.age) }, onChange: { vm.didChange(.age) })
            ValidatedField(label: "field.nationalId", text: $vm.nationalId, error: vm.errors[.nationalId],
                           onBlur: { vm.blur(.nationalId) }, onChange: { vm.didChange(.nationalId) })
            ValidatedField(label: "field.address", text: $vm.address, error: vm.errors[.address],
                           onBlur: { vm.blur(.address) }, onChange: { vm.didChange(.address) })
            ValidatedField(label: "field.telephone", text: $vm.telephone, error: vm.errors[.telephone], keyboard: .phonePad,
                           onBlur: { vm.blur(.telephone) }, onChange: { vm.didChange(.telephone) })
            ValidatedField(label: "field.password", text: $vm.password, error: vm.errors[.password], isSecure: true,
                           onBlur: { vm.blur(.password) }, onChange: { vm.didChange(.password) })
            Toggle("field.active", isOn: $vm.isActive).frame(minHeight: Tokens.minTarget)
            if let error = vm.submissionError {
                Text(String(describing: error)).foregroundStyle(Tokens.Palette.danger)
            }
        }
        .navigationTitle("clients.new")
        .toolbar {
            ToolbarItem(placement: .cancellationAction) { Button("common.cancel") { dismiss() } }
            ToolbarItem(placement: .confirmationAction) {
                Button("common.save") { Task { await vm.submit() } }
                    .disabled(vm.isSubmitting)
                    .accessibilityIdentifier("client.save")
            }
        }
        .onChange(of: vm.savedClient) { _, saved in if saved != nil { onSaved() } }
    }
}
