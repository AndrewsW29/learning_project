import Foundation

enum PropertyTag {
    case nuevo, destacado, oportunidad

    var label: String {
        switch self {
        case .nuevo:       return "NUEVO"
        case .destacado:   return "DESTACADO"
        case .oportunidad: return "OPORTUNIDAD"
        }
    }
}

struct Property: Identifiable, Hashable {
    let id: Int
    let imageURL: String
    let title: String
    let price: String
    let priceNote: String
    let location: String
    let beds: Int
    let baths: Int
    let area: Int
    let parking: Int
    let tag: PropertyTag?
    let agent: String
    let agentInitials: String
    var isFavorited: Bool

    static func == (lhs: Property, rhs: Property) -> Bool { lhs.id == rhs.id }
    func hash(into hasher: inout Hasher) { hasher.combine(id) }
}

let sampleListings: [Property] = [
    Property(
        id: 1,
        imageURL: "https://images.unsplash.com/photo-1568605114967-8130f3a36994?w=700&q=80",
        title: "Departamento moderno con vista",
        price: "$185.000", priceNote: "",
        location: "Cumbayá, Quito",
        beds: 3, baths: 2, area: 120, parking: 1,
        tag: .nuevo,
        agent: "Inmobiliaria Andes", agentInitials: "IA",
        isFavorited: true
    ),
    Property(
        id: 2,
        imageURL: "https://images.unsplash.com/photo-1512917774080-9991f1c4c750?w=700&q=80",
        title: "Casa familiar con jardín",
        price: "$245.000", priceNote: "",
        location: "Tumbaco, Quito",
        beds: 4, baths: 3, area: 220, parking: 2,
        tag: .destacado,
        agent: "RemaxPro", agentInitials: "RP",
        isFavorited: false
    ),
    Property(
        id: 3,
        imageURL: "https://images.unsplash.com/photo-1600596542815-ffad4c1539a9?w=700&q=80",
        title: "Quinta vacacional frente al mar",
        price: "$320.000", priceNote: "",
        location: "Salinas",
        beds: 5, baths: 4, area: 380, parking: 2,
        tag: .oportunidad,
        agent: "Salinas Realty", agentInitials: "SR",
        isFavorited: true
    ),
    Property(
        id: 4,
        imageURL: "https://images.unsplash.com/photo-1613490493576-7fde63acd811?w=700&q=80",
        title: "Suite amoblada Los Ceibos",
        price: "$650", priceNote: "/mes",
        location: "Los Ceibos, Guayaquil",
        beds: 1, baths: 1, area: 55, parking: 0,
        tag: nil,
        agent: "Costa Bienes", agentInitials: "CB",
        isFavorited: false
    ),
    Property(
        id: 5,
        imageURL: "https://images.unsplash.com/photo-1600047509807-ba8f99d2cdde?w=700&q=80",
        title: "Casa esquinera González Suárez",
        price: "$198.000", priceNote: "",
        location: "González Suárez, Quito",
        beds: 3, baths: 2, area: 180, parking: 1,
        tag: .destacado,
        agent: "Quito Casas", agentInitials: "QC",
        isFavorited: false
    ),
    Property(
        id: 6,
        imageURL: "https://images.unsplash.com/photo-1583608205776-bfd35f0d9f83?w=700&q=80",
        title: "Penthouse vistas al Cotopaxi",
        price: "$520.000", priceNote: "",
        location: "La Floresta, Quito",
        beds: 4, baths: 3, area: 310, parking: 2,
        tag: .nuevo,
        agent: "Elite Bienes", agentInitials: "EB",
        isFavorited: true
    ),
]
