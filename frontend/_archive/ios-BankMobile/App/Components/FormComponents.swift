import SwiftUI

/// Text field with a visible label and an inline error shown after blur.
struct ValidatedField: View {
    let label: LocalizedStringKey
    @Binding var text: String
    var error: String?
    var isSecure = false
    var keyboard: UIKeyboardType = .default
    var onBlur: () -> Void
    var onChange: () -> Void
    @FocusState private var focused: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: Tokens.Spacing.xs) {
            Text(label).font(.footnote).foregroundStyle(.secondary)
            Group {
                if isSecure { SecureField("", text: $text) } else { TextField("", text: $text) }
            }
            .keyboardType(keyboard)
            .focused($focused)
            .frame(minHeight: Tokens.minTarget)
            .textFieldStyle(.roundedBorder)
            .accessibilityLabel(Text(label))
            .accessibilityValue(Text(error ?? ""))
            .onChange(of: focused) { _, isFocused in if !isFocused { onBlur() } }
            .onChange(of: text) { _, _ in onChange() }
            if let error {
                Text(error).font(.caption).foregroundStyle(Tokens.Palette.danger)
            }
        }
    }
}

/// Picker restricted to the backend value sets (never free text).
struct ChoiceField: View {
    let label: LocalizedStringKey
    let options: [String]
    @Binding var selection: String
    var error: String?
    var onBlur: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: Tokens.Spacing.xs) {
            Picker(label, selection: $selection) {
                Text("—").tag("")
                ForEach(options, id: \.self) { Text($0).tag($0) }
            }
            .frame(minHeight: Tokens.minTarget)
            .onChange(of: selection) { _, _ in onBlur() }
            if let error {
                Text(error).font(.caption).foregroundStyle(Tokens.Palette.danger)
            }
        }
    }
}

extension View {
    /// Confirmation naming the item being deleted (FR-004).
    func confirmDelete(
        isPresented: Binding<Bool>,
        title: LocalizedStringKey,
        message: String,
        onConfirm: @escaping () -> Void
    ) -> some View {
        confirmationDialog(title, isPresented: isPresented, titleVisibility: .visible) {
            Button("common.delete", role: .destructive, action: onConfirm)
            Button("common.cancel", role: .cancel) {}
        } message: {
            Text(message)
        }
    }
}
