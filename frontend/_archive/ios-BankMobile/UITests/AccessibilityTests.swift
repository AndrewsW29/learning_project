import XCTest

final class AccessibilityTests: UITestCase {
    func testAuditEveryTab() throws {
        for title in ["Inicio", "Clientes", "Cuentas", "Movimientos", "Reporte"] {
            openTab(title)
            try app.performAccessibilityAudit()
        }
    }
}
