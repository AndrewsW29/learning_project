import BankCore
import SwiftUI

struct MovementDetailView: View {
    let environment: AppEnvironment
    let movement: MovementDTO
    let onChange: () -> Void
    @State private var confirmingDelete = false
    @State private var showingEdit = false
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        List {
            row("field.movementType", movement.movementType)
            row("field.accountNumber", movement.account?.accountNumber ?? "—")
            row("field.receiverAccount", movement.receiverAccount)
            row("field.receiverType", movement.receiverAccountType)
            row("field.amount", (movement.transferAmount ?? 0).formatted(.number.precision(.fractionLength(2))))
            row("field.date", movement.transferDate?.formatted(date: .abbreviated, time: .shortened) ?? "—")
        }
        .navigationTitle(movement.movementType)
        .toolbar {
            Button("common.edit") { showingEdit = true }
            Button("common.delete", role: .destructive) { confirmingDelete = true }
        }
        .confirmDelete(
            isPresented: $confirmingDelete,
            title: "movements.delete.title",
            message: String(localized: "movements.delete.message \(movement.receiverAccount)")
        ) {
            Task {
                if (try? await environment.movements.delete(id: movement.id ?? 0)) != nil { onChange(); dismiss() }
            }
        }
        .sheet(isPresented: $showingEdit) {
            NavigationStack {
                MovementFormView(environment: environment, movement: movement) {
                    showingEdit = false; onChange(); dismiss()
                }
            }
        }
    }

    private func row(_ label: LocalizedStringKey, _ value: String) -> some View {
        HStack { Text(label).foregroundStyle(.secondary); Spacer(); Text(value) }
            .accessibilityElement(children: .combine)
    }
}
