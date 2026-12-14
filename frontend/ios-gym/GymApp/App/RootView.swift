import SwiftUI

/// Four-tab shell from the design language: Today, Train, Eat, Progress.
struct RootView: View {
    var body: some View {
        TabView {
            TodayView()
                .tabItem { Label("Today", systemImage: "house") }
            TrainView()
                .tabItem { Label("Train", systemImage: "dumbbell") }
            EatView()
                .tabItem { Label("Eat", systemImage: "fork.knife") }
            ProgressTabView()
                .tabItem { Label("Progress", systemImage: "chart.line.uptrend.xyaxis") }
        }
        .tint(Tokens.Colors.accent)
    }
}
