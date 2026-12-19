import SwiftUI

/// Profile and settings with a units toggle (board: ios-profile).
struct ProfileView: View {
    @ObservedObject var viewModel: ProfileViewModel
    @EnvironmentObject private var environment: AppEnvironment
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            ViewStateView(state: viewModel.state, emptyMessage: "No profile found.",
                          onRetry: { Task { await viewModel.load() } }, content: { me in
                Form {
                    Section("You") {
                        TextField("Full name", text: $viewModel.fullName).textContentType(.name)
                        TextField("Preferred name", text: $viewModel.preferredName)
                        TextField("Phone", text: $viewModel.phone).textContentType(.telephoneNumber)
                        if !me.roleSummary.isEmpty {
                            StatusChipView(kind: .info, label: me.roleSummary)
                        }
                    }
                    if let client = me.clientProfile {
                        Section("Health") {
                            NavigationLink("Health screening (PAR-Q+)") {
                                ScreeningView(viewModel: ScreeningViewModel(
                                    api: environment.api, gymId: client.gymId, clientId: client.clientId))
                            }
                            .frame(minHeight: 44)
                        }
                    }
                    Section("Units") {
                        Picker("Units", selection: $viewModel.units) {
                            ForEach(UnitSystem.allCases) { Text($0.title).tag($0) }
                        }
                        .pickerStyle(.segmented)
                        Text("Stored values stay metric; this only changes what you see.")
                            .font(Tokens.Typography.footnote).foregroundStyle(Tokens.Colors.secondary)
                    }
                    Section {
                        if let problem = viewModel.problem {
                            Text(problem).foregroundStyle(Tokens.Colors.safetyText)
                        }
                        if viewModel.saved { Text("Saved.").foregroundStyle(Tokens.Colors.onTrackText) }
                        Button("Save changes") { Task { await viewModel.save() } }
                            .frame(maxWidth: .infinity, minHeight: 44)
                            .buttonStyle(.borderedProminent)
                            .disabled(viewModel.saving)
                    }
                }
            })
            .navigationTitle("Profile")
            .toolbar { Button("Done") { dismiss() } }
            .task { await viewModel.load() }
        }
    }
}
