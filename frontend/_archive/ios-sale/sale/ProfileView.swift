import SwiftUI

struct ProfileView: View {
    private struct MenuItem {
        let icon: String
        let label: String
        let badge: String?
    }

    private let menuItems: [MenuItem] = [
        .init(icon: "plus.square",                         label: "Publicar mi propiedad",       badge: "Gratis"),
        .init(icon: "bookmark",                            label: "Mis búsquedas guardadas",      badge: nil),
        .init(icon: "percent",                             label: "Simular crédito",              badge: nil),
        .init(icon: "bell",                                label: "Alertas y notificaciones",     badge: nil),
        .init(icon: "person",                              label: "Datos personales",             badge: nil),
        .init(icon: "lock",                                label: "Seguridad",                    badge: nil),
        .init(icon: "questionmark.circle",                 label: "Ayuda y soporte",              badge: nil),
        .init(icon: "rectangle.portrait.and.arrow.right",  label: "Cerrar sesión",                badge: nil),
    ]

    var body: some View {
        NavigationStack {
            ZStack {
                Color.surfaceTint.ignoresSafeArea()
                ScrollView(.vertical, showsIndicators: false) {
                    VStack(spacing: 0) {
                        profileHeader
                        menuList
                            .padding(.horizontal, 16)
                            .padding(.top, 16)
                            .padding(.bottom, 40)
                    }
                }
            }
            .navigationBarHidden(true)
        }
    }

    // MARK: Profile Header
    private var profileHeader: some View {
        VStack(spacing: 0) {
            // Avatar + user info
            HStack(spacing: 14) {
                Circle()
                    .fill(Color.brandYellow)
                    .frame(width: 60, height: 60)
                    .overlay(
                        Text("MV")
                            .font(.system(size: 22, weight: .heavy))
                            .foregroundStyle(Color.fg1)
                    )

                VStack(alignment: .leading, spacing: 4) {
                    Text("María Velasco")
                        .font(.system(size: 18, weight: .bold))
                        .foregroundStyle(.white)
                    Text("maria.v@email.com")
                        .font(.system(size: 12))
                        .foregroundStyle(.white.opacity(0.9))
                    Text("✓ Cuenta verificada")
                        .font(.system(size: 11))
                        .foregroundStyle(.white)
                        .padding(.horizontal, 8).padding(.vertical, 2)
                        .background(.white.opacity(0.18))
                        .clipShape(Capsule())
                }
                Spacer()
            }
            .padding(.top, 20)
            .padding(.horizontal, 16)

            // Stats grid
            HStack(spacing: 8) {
                ForEach([("8", "Favoritos"), ("3", "Búsquedas"), ("12", "Mensajes")], id: \.0) { n, label in
                    VStack(spacing: 2) {
                        Text(n)
                            .font(.system(size: 18, weight: .bold))
                            .foregroundStyle(.white)
                        Text(label)
                            .font(.system(size: 11))
                            .foregroundStyle(.white.opacity(0.9))
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 10)
                    .background(.white.opacity(0.15))
                    .clipShape(RoundedRectangle(cornerRadius: 10))
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 16)
            .padding(.bottom, 20)
        }
        .background(
            LinearGradient(
                colors: [Color.brandRed, Color.brandRed700],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
        )
    }

    // MARK: Menu List
    private var menuList: some View {
        VStack(spacing: 0) {
            ForEach(Array(menuItems.enumerated()), id: \.offset) { i, item in
                HStack(spacing: 12) {
                    ZStack {
                        RoundedRectangle(cornerRadius: 8)
                            .fill(Color.brandRed050)
                            .frame(width: 32, height: 32)
                        Image(systemName: item.icon)
                            .font(.system(size: 15))
                            .foregroundStyle(Color.brandRed)
                    }

                    Text(item.label)
                        .font(.system(size: 14, weight: .medium))
                        .foregroundStyle(Color.fg1)

                    Spacer()

                    if let badge = item.badge {
                        Text(badge)
                            .font(.system(size: 10, weight: .bold))
                            .foregroundStyle(Color.fg1)
                            .padding(.horizontal, 8).padding(.vertical, 3)
                            .background(Color.brandYellow)
                            .clipShape(Capsule())
                    }

                    Image(systemName: "chevron.right")
                        .font(.system(size: 13))
                        .foregroundStyle(Color.fg3)
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 14)
                .contentShape(Rectangle())

                if i < menuItems.count - 1 {
                    Divider().padding(.leading, 58)
                }
            }
        }
        .background(Color.white)
        .clipShape(RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.borderColor, lineWidth: 1))
    }
}

#Preview {
    ProfileView()
}
