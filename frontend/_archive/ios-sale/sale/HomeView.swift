import SwiftUI

struct HomeView: View {
    @State private var selectedOp = "Comprar"
    @State private var selectedProperty: Property?

    private let ops = ["Comprar", "Alquilar", "Proyectos"]
    private let categories: [(String, String)] = [
        ("Casas",    "house"),
        ("Deptos",   "building.2"),
        ("Suites",   "bed.double"),
        ("Terrenos", "tree"),
    ]

    var body: some View {
        NavigationStack {
            ZStack {
                Color.surfaceTint.ignoresSafeArea()
                ScrollView(.vertical, showsIndicators: false) {
                    VStack(alignment: .leading, spacing: 0) {
                        headerSection
                        greetingSection
                        searchBarSection
                        opTabsSection
                        categoriesSection
                        yellowBannerSection
                        featuredCarouselSection
                        recentSection
                    }
                    .padding(.bottom, 32)
                }
            }
            .navigationBarHidden(true)
            .navigationDestination(item: $selectedProperty) { p in
                DetailView(property: p)
            }
        }
    }

    // MARK: Header
    private var headerSection: some View {
        HStack {
            LogoView()
            Spacer()
            HStack(spacing: 8) {
                CircleIconButton(icon: "bell")
                CircleIconButton(icon: "line.3.horizontal")
            }
        }
        .padding(.horizontal, 16)
        .padding(.top, 14)
        .padding(.bottom, 4)
    }

    // MARK: Greeting
    private var greetingSection: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text("Hola, María.")
                .font(.system(size: 22, weight: .bold))
                .kerning(-0.3)
            Text("¿Qué buscás hoy?")
                .font(.system(size: 22, weight: .bold))
                .kerning(-0.3)
        }
        .foregroundStyle(Color.fg1)
        .padding(.horizontal, 16)
        .padding(.top, 16)
    }

    // MARK: Search Bar
    private var searchBarSection: some View {
        HStack(spacing: 10) {
            Image(systemName: "magnifyingglass")
                .foregroundStyle(Color.fg2)
            Text("Ciudad, barrio o código...")
                .font(.system(size: 14))
                .foregroundStyle(Color.fg3)
            Spacer()
        }
        .frame(height: 48)
        .padding(.horizontal, 16)
        .background(Color.white)
        .overlay(Capsule().stroke(Color.borderColor, lineWidth: 1))
        .clipShape(Capsule())
        .padding(.horizontal, 16)
        .padding(.top, 14)
    }

    // MARK: Operation Tabs
    private var opTabsSection: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(ops, id: \.self) { op in
                    Button { selectedOp = op } label: {
                        Text(op)
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(selectedOp == op ? .white : Color.fg1)
                            .padding(.horizontal, 16)
                            .padding(.vertical, 8)
                            .background(selectedOp == op ? Color.brandRed : Color.white)
                            .overlay(
                                Capsule().stroke(
                                    selectedOp == op ? Color.brandRed : Color.borderColor,
                                    lineWidth: 1
                                )
                            )
                            .clipShape(Capsule())
                    }
                }
            }
            .padding(.horizontal, 16)
        }
        .padding(.top, 14)
    }

    // MARK: Quick Categories
    private var categoriesSection: some View {
        LazyVGrid(
            columns: Array(repeating: GridItem(.flexible(), spacing: 10), count: 4),
            spacing: 10
        ) {
            ForEach(categories, id: \.0) { label, icon in
                Button {} label: {
                    VStack(spacing: 6) {
                        ZStack {
                            RoundedRectangle(cornerRadius: 10)
                                .fill(Color.brandRed050)
                                .frame(width: 36, height: 36)
                            Image(systemName: icon)
                                .font(.system(size: 16))
                                .foregroundStyle(Color.brandRed)
                        }
                        Text(label)
                            .font(.system(size: 11, weight: .medium))
                            .foregroundStyle(Color.fg1)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 12)
                    .background(Color.white)
                    .overlay(
                        RoundedRectangle(cornerRadius: 12).stroke(Color.borderColor, lineWidth: 1)
                    )
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                }
            }
        }
        .padding(.horizontal, 16)
        .padding(.top, 20)
    }

    // MARK: Yellow Banner
    private var yellowBannerSection: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 4) {
                Text("Publicá tu propiedad gratis")
                    .font(.system(size: 15, weight: .heavy))
                    .foregroundStyle(Color.fg1)
                Text("Llegá a miles de compradores hoy.")
                    .font(.system(size: 11))
                    .foregroundStyle(Color.fg1.opacity(0.72))
            }
            Spacer()
            Button {} label: {
                Text("Publicar")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundStyle(.white)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 10)
                    .background(Color.fg1)
                    .clipShape(RoundedRectangle(cornerRadius: 10))
            }
        }
        .padding(16)
        .background(Color.brandYellow)
        .clipShape(RoundedRectangle(cornerRadius: 14))
        .padding(.horizontal, 16)
        .padding(.top, 20)
    }

    // MARK: Featured Carousel
    private var featuredCarouselSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text("Destacados para vos")
                    .font(.system(size: 16, weight: .bold))
                    .foregroundStyle(Color.fg1)
                Spacer()
                Button {} label: {
                    Text("Ver todo")
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundStyle(Color.brandRed)
                }
            }
            .padding(.horizontal, 16)

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 12) {
                    ForEach(sampleListings) { p in
                        Button {
                            selectedProperty = p
                        } label: {
                            PropertyCardTall(property: p)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 4)
            }
        }
        .padding(.top, 24)
    }

    // MARK: Recent / Nearby
    private var recentSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Cerca de tu última búsqueda")
                .font(.system(size: 16, weight: .bold))
                .foregroundStyle(Color.fg1)
                .padding(.horizontal, 16)

            VStack(spacing: 10) {
                ForEach(sampleListings.prefix(3)) { p in
                    Button {
                        selectedProperty = p
                    } label: {
                        PropertyCardWide(property: p)
                    }
                    .buttonStyle(.plain)
                    .padding(.horizontal, 16)
                }
            }
        }
        .padding(.top, 20)
    }
}

#Preview {
    HomeView()
}
