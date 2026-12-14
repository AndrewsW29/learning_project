import SwiftUI

struct SearchView: View {
    @State private var searchText = "Quito, Cumbayá"
    @State private var selectedTab = "Comprar"
    @State private var selectedProperty: Property?

    private let tabs = ["Comprar", "Alquilar", "Proyectos"]

    var body: some View {
        NavigationStack {
            ZStack {
                Color.surfaceTint.ignoresSafeArea()
                VStack(spacing: 0) {
                    stickyHeader
                    resultsList
                }
            }
            .navigationBarHidden(true)
            .navigationDestination(item: $selectedProperty) { p in
                DetailView(property: p)
            }
        }
    }

    // MARK: Sticky Header
    private var stickyHeader: some View {
        VStack(spacing: 12) {
            // Search input
            HStack(spacing: 10) {
                Image(systemName: "magnifyingglass").foregroundStyle(Color.fg2)
                TextField("Barrio o zona...", text: $searchText)
                    .font(.system(size: 14))
                if !searchText.isEmpty {
                    Button { searchText = "" } label: {
                        Image(systemName: "xmark.circle.fill").foregroundStyle(Color.fg3)
                    }
                }
            }
            .frame(height: 44)
            .padding(.horizontal, 14)
            .background(Color.white)
            .overlay(Capsule().stroke(Color.borderColor, lineWidth: 1))
            .clipShape(Capsule())
            .padding(.horizontal, 16)

            // Filter chip strip
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 6) {
                    ForEach(tabs, id: \.self) { t in
                        FilterPill(label: t, isSelected: selectedTab == t) {
                            selectedTab = t
                        }
                    }
                    Rectangle()
                        .fill(Color.borderColor)
                        .frame(width: 1, height: 20)
                    FilterPill(label: "Departamento", isSelected: false) {}
                    FilterPill(label: "Casa",         isSelected: false) {}
                    FilterPill(label: "Hasta $300k",  isSelected: false) {}
                    FilterPill(label: "3+ hab.",       isSelected: false) {}
                    FilterPill(
                        label: "Más filtros",
                        isSelected: false,
                        icon: "slider.horizontal.3"
                    ) {}
                }
                .padding(.horizontal, 16)
            }
        }
        .padding(.top, 14)
        .padding(.bottom, 12)
        .background(Color.white)
        .overlay(
            Rectangle()
                .frame(height: 1)
                .foregroundStyle(Color.borderColor),
            alignment: .bottom
        )
    }

    // MARK: Results List
    private var resultsList: some View {
        ScrollView(.vertical, showsIndicators: false) {
            LazyVStack(spacing: 0) {
                // Count + sort row
                HStack {
                    Group {
                        Text("**1.247**")
                            .foregroundStyle(Color.fg1)
                        + Text(" resultados")
                            .foregroundStyle(Color.fg2)
                    }
                    .font(.system(size: 13))

                    Spacer()

                    HStack(spacing: 8) {
                        ChipButton(icon: "map",                 label: "Mapa")
                        ChipButton(icon: "arrow.up.arrow.down", label: "Ordenar")
                    }
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)

                // Property cards
                ForEach(Array((sampleListings + sampleListings).enumerated()), id: \.offset) { _, p in
                    Button {
                        selectedProperty = p
                    } label: {
                        PropertyCardWide(property: p)
                    }
                    .buttonStyle(.plain)
                    .padding(.horizontal, 16)
                    .padding(.bottom, 12)
                }

                Spacer(minLength: 32)
            }
        }
    }
}

#Preview {
    SearchView()
}
