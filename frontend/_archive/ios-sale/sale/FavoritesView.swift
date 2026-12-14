import SwiftUI

struct FavoritesView: View {
    @State private var selectedFilter = "Todos (8)"
    @State private var selectedProperty: Property?

    private let filters = ["Todos (8)", "Casas (3)", "Deptos (4)", "Alquiler (1)"]
    private var favorited: [Property] { sampleListings.filter { _ in true } }

    var body: some View {
        NavigationStack {
            ZStack {
                Color.surfaceTint.ignoresSafeArea()
                VStack(spacing: 0) {
                    headerRow
                    filterStrip
                    list
                }
            }
            .navigationBarHidden(true)
            .navigationDestination(item: $selectedProperty) { p in
                DetailView(property: p)
            }
        }
    }

    private var headerRow: some View {
        HStack {
            Text("Mis favoritos")
                .font(.system(size: 22, weight: .bold))
                .kerning(-0.3)
                .foregroundStyle(Color.fg1)
            Spacer()
            CircleIconButton(icon: "ellipsis")
        }
        .padding(.horizontal, 16)
        .padding(.top, 14)
        .padding(.bottom, 8)
    }

    private var filterStrip: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(filters, id: \.self) { f in
                    Button { selectedFilter = f } label: {
                        Text(f)
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(selectedFilter == f ? .white : Color.fg1)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 6)
                            .background(selectedFilter == f ? Color.brandRed : Color.white)
                            .overlay(
                                Capsule().stroke(
                                    selectedFilter == f ? Color.brandRed : Color.borderColor,
                                    lineWidth: 1
                                )
                            )
                            .clipShape(Capsule())
                    }
                }
            }
            .padding(.horizontal, 16)
        }
        .padding(.bottom, 12)
    }

    private var list: some View {
        ScrollView(.vertical, showsIndicators: false) {
            LazyVStack(spacing: 12) {
                ForEach(favorited) { p in
                    Button {
                        selectedProperty = p
                    } label: {
                        PropertyCardWide(property: p)
                    }
                    .buttonStyle(.plain)
                    .padding(.horizontal, 16)
                }
            }
            .padding(.bottom, 32)
        }
    }
}

#Preview {
    FavoritesView()
}
