import BankCore
import SwiftUI

enum AppTab: String, CaseIterable, Identifiable {
    case home, clients, accounts, movements, report
    var id: String { rawValue }

    var title: LocalizedStringKey {
        switch self {
        case .home: "tab.home"
        case .clients: "tab.clients"
        case .accounts: "tab.accounts"
        case .movements: "tab.movements"
        case .report: "tab.report"
        }
    }

    var systemImage: String {
        switch self {
        case .home: "house"
        case .clients: "person.2"
        case .accounts: "creditcard"
        case .movements: "arrow.left.arrow.right"
        case .report: "doc.text.magnifyingglass"
        }
    }
}

/// iPhone: `TabView`. iPad (regular width): sidebar with `NavigationSplitView`.
struct RootView: View {
    let environment: AppEnvironment
    @State private var selection: AppTab = .home
    @Environment(\.horizontalSizeClass) private var sizeClass
    @State private var connectivity = ConnectivityMonitor()

    var body: some View {
        layout
            .safeAreaInset(edge: .top) {
                if !connectivity.isOnline {
                    Label("state.offline.title", systemImage: "wifi.slash")
                        .frame(maxWidth: .infinity, minHeight: Tokens.minTarget)
                        .background(.yellow.opacity(0.3))
                        .accessibilityIdentifier("offline.banner")
                }
            }
    }

    @ViewBuilder
    private var layout: some View {
        if sizeClass == .regular {
            NavigationSplitView {
                List(AppTab.allCases, selection: $selection) { tab in
                    Label(tab.title, systemImage: tab.systemImage).tag(tab)
                }
                .navigationTitle("Banco")
            } detail: {
                content(for: selection)
            }
        } else {
            TabView(selection: $selection) {
                ForEach(AppTab.allCases) { tab in
                    content(for: tab)
                        .tabItem { Label(tab.title, systemImage: tab.systemImage) }
                        .tag(tab)
                }
            }
        }
    }

    @ViewBuilder
    private func content(for tab: AppTab) -> some View {
        NavigationStack {
            switch tab {
            case .home: HomeView(environment: environment, onSelect: { selection = $0 })
            case .clients: ClientListView(environment: environment)
            case .accounts: AccountListView(environment: environment)
            case .movements: MovementListView(environment: environment)
            case .report: ReportView(environment: environment)
            }
        }
    }
}
