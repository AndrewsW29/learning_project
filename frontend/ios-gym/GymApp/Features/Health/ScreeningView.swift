import SwiftUI

/// The PAR-Q+ questionnaire (board: ios-health). A "yes" never blocks saving; it asks for a doctor's clearance.
struct ScreeningView: View {
    @ObservedObject var viewModel: ScreeningViewModel

    var body: some View {
        Form {
            Section("Last screening") {
                ViewStateView(state: viewModel.latest, emptyMessage: "No screening yet.",
                              onRetry: { Task { await viewModel.load() } }, content: { record in
                    if record.needsClearance {
                        StatusChipView(kind: .safety, label: "Clearance needed")
                    } else {
                        StatusChipView(kind: .onTrack,
                                       label: record.clearanceRequired ? "Cleared" : "No clearance needed")
                    }
                })
            }
            Section("Questions") {
                ForEach(ParQQuestions.all) { question in
                    VStack(alignment: .leading, spacing: 8) {
                        Text(question.text).font(Tokens.Typography.body)
                        Picker(question.text, selection: binding(for: question.id)) {
                            Text("No").tag(Bool?.some(false))
                            Text("Yes").tag(Bool?.some(true))
                        }
                        .pickerStyle(.segmented)
                        .labelsHidden()
                    }
                    .frame(minHeight: 44)
                }
            }
            Section("Signature") {
                TextField("Signed name", text: $viewModel.signedName).textContentType(.name)
                DatePicker("Signature date", selection: $viewModel.signedOn, in: ...Date(), displayedComponents: .date)
            }
            Section {
                if let problem = viewModel.problem {
                    Text(problem).foregroundStyle(Tokens.Colors.safetyText)
                }
                if let message = viewModel.resultMessage {
                    Text(message).foregroundStyle(Tokens.Colors.onTrackText)
                }
                Button("Save screening") { Task { await viewModel.submit() } }
                    .frame(maxWidth: .infinity, minHeight: 44)
                    .buttonStyle(.borderedProminent)
                    .disabled(viewModel.saving)
            }
        }
        .navigationTitle("Health screening")
        .task { await viewModel.load() }
    }

    private func binding(for id: String) -> Binding<Bool?> {
        Binding(get: { viewModel.answers[id] }, set: { viewModel.answers[id] = $0 })
    }
}
