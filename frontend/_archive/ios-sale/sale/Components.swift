import SwiftUI

// MARK: - Logo

struct LogoView: View {
    var body: some View {
        Text("plusvalia")
            .font(.system(size: 22, weight: .heavy, design: .rounded))
            .foregroundStyle(Color.brandRed)
            .kerning(-0.4)
    }
}

// MARK: - Tag Chip

struct TagChipView: View {
    let tag: PropertyTag

    private var bgColor: Color {
        switch tag {
        case .nuevo:       return .brandRed
        case .destacado:   return .brandYellow
        case .oportunidad: return .successGreen
        }
    }

    private var fgColor: Color {
        switch tag {
        case .nuevo:       return .white
        case .destacado:   return .fg1
        case .oportunidad: return .white
        }
    }

    var body: some View {
        Text(tag.label)
            .font(.system(size: 10, weight: .bold))
            .kerning(0.5)
            .foregroundStyle(fgColor)
            .padding(.horizontal, 8)
            .padding(.vertical, 3)
            .background(bgColor)
            .clipShape(Capsule())
    }
}

// MARK: - Spec Row

struct SpecRowView: View {
    let beds: Int
    let baths: Int
    let area: Int

    var body: some View {
        HStack(spacing: 10) {
            SpecItem(icon: "bed.double", value: "\(beds)")
            SpecItem(icon: "shower",     value: "\(baths)")
            SpecItem(icon: "ruler",      value: "\(area)m²")
        }
    }
}

private struct SpecItem: View {
    let icon: String
    let value: String

    var body: some View {
        HStack(spacing: 3) {
            Image(systemName: icon).font(.system(size: 11))
            Text(value).font(.system(size: 11))
        }
        .foregroundStyle(Color.fg2)
    }
}

// MARK: - Circle Icon Button

struct CircleIconButton: View {
    let icon: String
    var action: (() -> Void)? = nil

    var body: some View {
        Button { action?() } label: {
            Image(systemName: icon)
                .font(.system(size: 16))
                .foregroundStyle(Color.fg1)
                .frame(width: 36, height: 36)
                .background(Color.white)
                .overlay(Circle().stroke(Color.borderColor, lineWidth: 1))
                .clipShape(Circle())
        }
    }
}

// MARK: - Filter Pill

struct FilterPill: View {
    let label: String
    let isSelected: Bool
    var icon: String? = nil
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 4) {
                if let icon {
                    Image(systemName: icon).font(.system(size: 11))
                }
                Text(label).font(.system(size: 12, weight: .medium))
            }
            .foregroundStyle(isSelected ? Color.brandRed : Color.fg1)
            .padding(.horizontal, 12)
            .padding(.vertical, 6)
            .background(isSelected ? Color.brandRed050 : Color.white)
            .overlay(
                Capsule().stroke(
                    isSelected ? Color.brandRed : Color.borderColor,
                    lineWidth: isSelected ? 1.5 : 1
                )
            )
            .clipShape(Capsule())
        }
    }
}

// MARK: - Chip Button (sort/map)

struct ChipButton: View {
    let icon: String
    let label: String

    var body: some View {
        HStack(spacing: 5) {
            Image(systemName: icon).font(.system(size: 12))
            Text(label).font(.system(size: 12, weight: .medium))
        }
        .foregroundStyle(Color.fg1)
        .padding(.horizontal, 10)
        .padding(.vertical, 6)
        .background(Color.white)
        .overlay(Capsule().stroke(Color.borderColor, lineWidth: 1))
        .clipShape(Capsule())
    }
}

// MARK: - Property Card — Wide (horizontal)

struct PropertyCardWide: View {
    let property: Property

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            // Thumbnail
            ZStack(alignment: .topLeading) {
                AsyncImage(url: URL(string: property.imageURL)) { phase in
                    switch phase {
                    case .success(let img): img.resizable().scaledToFill()
                    default: Color.surfaceSunken
                    }
                }
                .frame(width: 110, height: 110)
                .clipped()
                .clipShape(RoundedRectangle(cornerRadius: 10))

                if let tag = property.tag {
                    TagChipView(tag: tag).padding(6)
                }
            }
            .frame(width: 110, height: 110)

            // Info
            VStack(alignment: .leading, spacing: 0) {
                Text(property.price + property.priceNote)
                    .font(.system(size: 18, weight: .bold))
                    .kerning(-0.2)
                    .foregroundStyle(Color.brandRed)

                Text(property.title)
                    .font(.system(size: 13, weight: .medium))
                    .foregroundStyle(Color.fg1)
                    .lineLimit(1)
                    .padding(.top, 2)

                HStack(spacing: 3) {
                    Image(systemName: "mappin").font(.system(size: 10))
                    Text(property.location).font(.system(size: 11)).lineLimit(1)
                }
                .foregroundStyle(Color.fg2)
                .padding(.top, 3)

                Spacer(minLength: 6)

                SpecRowView(beds: property.beds, baths: property.baths, area: property.area)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .frame(height: 110)
        }
        .padding(10)
        .background(Color.white)
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.borderColor, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 12))
    }
}

// MARK: - Property Card — Tall (vertical, image on top)

struct PropertyCardTall: View {
    let property: Property
    @State private var isFav: Bool

    init(property: Property) {
        self.property = property
        self._isFav = State(initialValue: property.isFavorited)
    }

    var body: some View {
        VStack(spacing: 0) {
            // Image
            ZStack {
                AsyncImage(url: URL(string: property.imageURL)) { phase in
                    switch phase {
                    case .success(let img): img.resizable().scaledToFill()
                    default: Color.surfaceSunken
                    }
                }
                .frame(width: 220, height: 165)
                .clipped()

                // Top overlays
                HStack(alignment: .top) {
                    if let tag = property.tag {
                        TagChipView(tag: tag)
                    }
                    Spacer()
                    Button { isFav.toggle() } label: {
                        Image(systemName: isFav ? "heart.fill" : "heart")
                            .font(.system(size: 14))
                            .foregroundStyle(isFav ? Color.brandRed : Color.fg1)
                            .frame(width: 30, height: 30)
                            .background(.white.opacity(0.92))
                            .clipShape(Circle())
                    }
                }
                .padding(8)
                .frame(maxHeight: .infinity, alignment: .top)
            }
            .frame(width: 220, height: 165)

            // Info
            VStack(alignment: .leading, spacing: 4) {
                Text(property.price + property.priceNote)
                    .font(.system(size: 18, weight: .bold))
                    .kerning(-0.2)
                    .foregroundStyle(Color.brandRed)

                Text(property.title)
                    .font(.system(size: 13, weight: .medium))
                    .foregroundStyle(Color.fg1)
                    .lineLimit(1)

                HStack(spacing: 3) {
                    Image(systemName: "mappin").font(.system(size: 10))
                    Text(property.location).font(.system(size: 11)).lineLimit(1)
                }
                .foregroundStyle(Color.fg2)

                SpecRowView(beds: property.beds, baths: property.baths, area: property.area)
                    .padding(.top, 2)
            }
            .padding(12)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Color.white)
        }
        .frame(width: 220)
        .background(Color.white)
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.borderColor, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 12))
    }
}
