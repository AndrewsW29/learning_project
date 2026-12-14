//
//  ContentView.swift
//  sale
//
//  Created by Andres Silva on 5/25/26.
//

import SwiftUI

struct ContentView: View {
    @State private var selectedTab = "home"

    var body: some View {
        TabView(selection: $selectedTab) {
            HomeView()
                .tabItem {
                    Label("Inicio",    systemImage: selectedTab == "home"      ? "house.fill"     : "house")
                }
                .tag("home")

            SearchView()
                .tabItem {
                    Label("Buscar",    systemImage: "magnifyingglass")
                }
                .tag("search")

            FavoritesView()
                .tabItem {
                    Label("Favoritos", systemImage: selectedTab == "favorites" ? "heart.fill"     : "heart")
                }
                .tag("favorites")

            MessagesView()
                .tabItem {
                    Label("Mensajes",  systemImage: selectedTab == "messages"  ? "envelope.fill"  : "envelope")
                }
                .tag("messages")

            ProfileView()
                .tabItem {
                    Label("Perfil",    systemImage: selectedTab == "profile"   ? "person.fill"    : "person")
                }
                .tag("profile")
        }
        .tint(Color.brandRed)
    }
}

struct MessagesView: View {
    var body: some View {
        NavigationStack {
            ZStack {
                Color.surfaceTint.ignoresSafeArea()
                VStack(spacing: 12) {
                    Image(systemName: "envelope.open")
                        .font(.system(size: 40))
                        .foregroundStyle(Color.fg3)
                    Text("No tenés mensajes nuevos")
                        .font(.system(size: 15))
                        .foregroundStyle(Color.fg2)
                }
            }
            .navigationTitle("Mensajes")
        }
    }
}

#Preview {
    ContentView()
}
