import BankCore
import SwiftUI

struct ClientDetailView: View {
    let environment: AppEnvironment
    let client: ClientDTO
    let onChange: () -> Void
    @State private var confirmingDelete = false
    @State private var showingEdit = false
    @State private var deleteError: UIError?
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        List {
            row("field.name", client.person?.name)
            row("field.gender", client.person?.gender)
            row("field.age", client.person?.age.description)
            row("field.nationalId", client.person?.nationalId)
            row("field.address", client.person?.address)
            row("field.telephone", client.person?.telephone)
            HStack { Text("field.active"); Spacer(); StatusChip(isActive: client.status ?? false) }
            if let deleteError { Text(String(describing: deleteError)).foregroundStyle(Tokens.Palette.danger) }
        }
        .navigationTitle(client.person?.name ?? "")
        .toolbar {
            Button("common.edit") { showingEdit = true }
            Button("common.delete", role: .destructive) { confirmingDelete = true }
                .accessibilityIdentifier("client.delete")
        }
        .confirmDelete(
            isPresented: $confirmingDelete,
            title: "clients.delete.title",
            message: String(localized: "clients.delete.message \(client.person?.name ?? "")")
        ) {
            Task {
                do {
                    _ = try await environment.clients.delete(id: client.id ?? 0)
                    onChange(); dismiss()
                } catch { deleteError = error as? UIError ?? .unknown(error.localizedDescription) }
            }
        }
        .sheet(isPresented: $showingEdit) {
            NavigationStack {
                ClientFormView(environment: environment, client: client) {
                    showingEdit = false; onChange(); dismiss()
                }
            }
        }
    }

    private func row(_ label: LocalizedStringKey, _ value: String?) -> some View {
        HStack { Text(label).foregroundStyle(.secondary); Spacer(); Text(value ?? "—") }
            .accessibilityElement(children: .combine)
    }
}
