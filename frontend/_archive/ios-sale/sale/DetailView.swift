import SwiftUI

struct DetailView: View {
    let property: Property
    @State private var isFavorited: Bool
    @Environment(\.dismiss) private var dismiss

    private let amenities: [(String, String)] = [
        ("wifi",         "Wifi"),
        ("dumbbell",     "Gimnasio"),
        ("drop.circle",  "Piscina"),
        ("lock.shield",  "Seguridad 24h"),
        ("leaf",         "Áreas verdes"),
        ("sun.max",      "Balcón"),
    ]

    private let specItems: [(String, String, String)] = []

    init(property: Property) {
        self.property = property
        self._isFavorited = State(initialValue: property.isFavorited)
    }

    var body: some View {
        ZStack(alignment: .bottom) {
            Color.white.ignoresSafeArea()

            ScrollView(.vertical, showsIndicators: false) {
                VStack(spacing: 0) {
                    heroImage
                    contentSection
                    Spacer(minLength: 32)
                }
                .padding(.bottom, 80)
            }
            .ignoresSafeArea(edges: .top)

            stickyBottomBar
        }
        .navigationBarHidden(true)
        .ignoresSafeArea(edges: .bottom)
    }

    // MARK: Hero Image
    private var heroImage: some View {
        ZStack {
            AsyncImage(url: URL(string: property.imageURL)) { phase in
                switch phase {
                case .success(let img): img.resizable().scaledToFill()
                default: Color.surfaceSunken
                }
            }
            .frame(maxWidth: .infinity)
            .frame(height: 300)
            .clipped()

            // Controls overlay
            VStack(spacing: 0) {
                HStack {
                    Button { dismiss() } label: {
                        Image(systemName: "chevron.left")
                            .font(.system(size: 16, weight: .semibold))
                            .foregroundStyle(Color.fg1)
                            .frame(width: 36, height: 36)
                            .background(.white.opacity(0.95))
                            .clipShape(Circle())
                    }
                    Spacer()
                    HStack(spacing: 8) {
                        Button {} label: {
                            Image(systemName: "square.and.arrow.up")
                                .font(.system(size: 15))
                                .foregroundStyle(Color.fg1)
                                .frame(width: 36, height: 36)
                                .background(.white.opacity(0.95))
                                .clipShape(Circle())
                        }
                        Button { isFavorited.toggle() } label: {
                            Image(systemName: isFavorited ? "heart.fill" : "heart")
                                .font(.system(size: 15))
                                .foregroundStyle(isFavorited ? Color.brandRed : Color.fg1)
                                .frame(width: 36, height: 36)
                                .background(.white.opacity(0.95))
                                .clipShape(Circle())
                        }
                    }
                }
                .padding(.horizontal, 14)
                .padding(.top, 56)

                Spacer()

                HStack {
                    HStack(spacing: 4) {
                        if let tag = property.tag { TagChipView(tag: tag) }
                        if property.tag == .nuevo {
                            TagChipView(tag: .destacado)
                        }
                    }
                    Spacer()
                    HStack(spacing: 4) {
                        Image(systemName: "photo").font(.system(size: 11))
                        Text("1 / 24").font(.system(size: 11, weight: .medium))
                    }
                    .foregroundStyle(.white)
                    .padding(.horizontal, 10).padding(.vertical, 4)
                    .background(Color.black.opacity(0.6))
                    .clipShape(Capsule())
                }
                .padding(.horizontal, 12)
                .padding(.bottom, 12)
            }
        }
        .frame(height: 300)
    }

    // MARK: Content Section
    private var contentSection: some View {
        VStack(alignment: .leading, spacing: 0) {
            Group {
                // Price
                Text(property.price + property.priceNote)
                    .font(.system(size: 30, weight: .heavy))
                    .kerning(-0.5)
                    .foregroundStyle(Color.brandRed)
                    .padding(.top, 16)

                if property.priceNote.isEmpty {
                    Text("$1.541 / m² · Expensas $95 / mes")
                        .font(.system(size: 11))
                        .foregroundStyle(Color.fg2)
                        .padding(.top, 4)
                }

                Text(property.title)
                    .font(.system(size: 19, weight: .bold))
                    .kerning(-0.2)
                    .foregroundStyle(Color.fg1)
                    .padding(.top, 12)

                HStack(spacing: 4) {
                    Image(systemName: "mappin").font(.system(size: 12))
                    Text("Av. Interoceánica · \(property.location)")
                        .font(.system(size: 13))
                }
                .foregroundStyle(Color.fg2)
                .padding(.top, 6)
            }
            .padding(.horizontal, 16)

            // Quick specs bar
            quickSpecsBar
                .padding(.horizontal, 16)
                .padding(.top, 16)

            // Description
            VStack(alignment: .leading, spacing: 8) {
                Text("Descripción")
                    .font(.system(size: 15, weight: .bold))
                    .foregroundStyle(Color.fg1)
                Text("A estrenar en Cumbayá. Tres habitaciones, dos baños, balcón con vista al valle. Acabados de primera, ventanales de piso a techo. Edificio con piscina, gimnasio y seguridad 24h.")
                    .font(.system(size: 13))
                    .foregroundStyle(Color.fg1)
                    .lineSpacing(4)
            }
            .padding(.horizontal, 16)
            .padding(.top, 20)

            // Amenities
            VStack(alignment: .leading, spacing: 10) {
                Text("Amenidades")
                    .font(.system(size: 15, weight: .bold))
                    .foregroundStyle(Color.fg1)

                LazyVGrid(
                    columns: [GridItem(.adaptive(minimum: 120), spacing: 6)],
                    spacing: 6
                ) {
                    ForEach(amenities, id: \.1) { icon, label in
                        HStack(spacing: 5) {
                            Image(systemName: icon)
                                .font(.system(size: 12))
                                .foregroundStyle(Color.brandRed)
                            Text(label)
                                .font(.system(size: 11))
                                .foregroundStyle(Color.fg1)
                        }
                        .padding(.horizontal, 10)
                        .padding(.vertical, 6)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(Color.white)
                        .overlay(Capsule().stroke(Color.borderColor, lineWidth: 1))
                        .clipShape(Capsule())
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 20)

            // Agent card
            agentCard
                .padding(.horizontal, 16)
                .padding(.top, 20)
        }
        .background(Color.white)
    }

    // MARK: Quick Specs Bar
    private var quickSpecsBar: some View {
        let specs: [(String, String, String)] = [
            ("bed.double",      "\(property.beds)",    "hab."),
            ("shower",          "\(property.baths)",   "baños"),
            ("ruler",           "\(property.area)",    "m²"),
            ("car",             "\(property.parking)", "cochera"),
        ]

        return HStack(spacing: 0) {
            ForEach(specs.indices, id: \.self) { i in
                let s = specs[i]
                VStack(spacing: 2) {
                    Image(systemName: s.0)
                        .font(.system(size: 18))
                        .foregroundStyle(Color.brandRed)
                    Text(s.1)
                        .font(.system(size: 14, weight: .bold))
                        .foregroundStyle(Color.fg1)
                    Text(s.2)
                        .font(.system(size: 10))
                        .foregroundStyle(Color.fg2)
                }
                .frame(maxWidth: .infinity)
            }
        }
        .padding(.vertical, 14)
        .background(Color.surfaceTint)
        .clipShape(RoundedRectangle(cornerRadius: 12))
    }

    // MARK: Agent Card
    private var agentCard: some View {
        HStack(spacing: 12) {
            Circle()
                .fill(Color.brandRed)
                .frame(width: 44, height: 44)
                .overlay(
                    Text(property.agentInitials)
                        .font(.system(size: 16, weight: .bold))
                        .foregroundStyle(.white)
                )

            VStack(alignment: .leading, spacing: 2) {
                Text(property.agent)
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(Color.fg1)
                Text("★ 4.8 · 142 publicaciones")
                    .font(.system(size: 11))
                    .foregroundStyle(Color.fg2)
            }

            Spacer()

            Button {} label: {
                Image(systemName: "phone")
                    .font(.system(size: 16))
                    .foregroundStyle(Color.brandRed)
                    .frame(width: 36, height: 36)
                    .background(Color.white)
                    .overlay(Circle().stroke(Color.borderColor, lineWidth: 1))
                    .clipShape(Circle())
            }
        }
        .padding(14)
        .background(Color.white)
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.borderColor, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 12))
    }

    // MARK: Sticky CTA Bar
    private var stickyBottomBar: some View {
        HStack(spacing: 8) {
            Button {} label: {
                HStack(spacing: 6) {
                    Image(systemName: "message").font(.system(size: 14))
                    Text("Mensaje").font(.system(size: 13, weight: .semibold))
                }
                .frame(maxWidth: .infinity)
                .frame(height: 46)
                .foregroundStyle(Color.brandRed)
                .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.brandRed, lineWidth: 1))
            }

            Button {} label: {
                HStack(spacing: 6) {
                    Image(systemName: "phone.fill").font(.system(size: 14))
                    Text("Contactar agente").font(.system(size: 13, weight: .bold))
                }
                .frame(maxWidth: .infinity)
                .frame(height: 46)
                .foregroundStyle(.white)
                .background(Color.brandRed)
                .clipShape(RoundedRectangle(cornerRadius: 10))
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .background(
            Color.white
                .overlay(
                    Rectangle().frame(height: 1).foregroundStyle(Color.borderColor),
                    alignment: .top
                )
        )
        .padding(.bottom, 4)
    }
}

#Preview {
    NavigationStack {
        DetailView(property: sampleListings[0])
    }
}
