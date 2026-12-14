import BankCore
import SwiftUI

struct HomeView: View {
    let environment: AppEnvironment
    let onSelect: (AppTab) -> Void

    private let columns = [GridItem(.adaptive(minimum: 150), spacing: Tokens.Spacing.md)]

    var body: some View {
        ScrollView {
            LazyVGrid(columns: columns, spacing: Tokens.Spacing.md) {
                ForEach(AppTab.allCases.filter { $0 != .home }) { tab in
                    Button { onSelect(tab) } label: {
                        VStack(spacing: Tokens.Spacing.sm) {
                            Image(systemName: tab.systemImage).font(.title)
                            Text(tab.title).font(.headline)
                        }
                        .frame(maxWidth: .infinity, minHeight: 110)
                        .background(Tokens.Palette.surface, in: RoundedRectangle(cornerRadius: Tokens.Radius.card))
                    }
                    .buttonStyle(.plain)
                    .accessibilityIdentifier("home.\(tab.rawValue)")
                }
            }
            .padding(Tokens.Spacing.md)
        }
        .background(Tokens.Palette.background)
        .navigationTitle("home.title")
    }
}
