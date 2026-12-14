package com.bank.mobile.domain

/** Domain models; field names follow specs/002-banking-ui-design/data-model.md. */
data class Client(
    val id: String, val nombre: String, val genero: String, val edad: Int,
    val identificacion: String, val direccion: String, val telefono: String, val activo: Boolean,
)

data class Account(val numero: String, val tipo: String, val saldo: String, val activo: Boolean, val titular: String)

data class Movement(
    val id: String, val fecha: String, val tipo: String, val origen: String,
    val receptora: String, val tipoReceptora: String, val valor: String,
)

/** Sample data used by the design-faithful UI layer (same values as config/ux-ui/screens/*.html). */
object SampleData {
    val clients = listOf(
        Client("1", "Jose Lema", "Masculino", 32, "1234567890", "Otavalo sn y principal", "098254785", true),
        Client("2", "Marianela Montalvo", "Femenino", 29, "1710034065", "Amazonas y NNUU", "097548965", true),
        Client("3", "Juan Osorio", "Masculino", 41, "1098765432", "13 junio y Equinoccial", "098874587", false),
    )
    val accounts = listOf(
        Account("478758", "Ahorro", "2.000,00", true, "Jose Lema"),
        Account("225487", "Corriente", "100,00", true, "Marianela Montalvo"),
        Account("495878", "Ahorro", "0,00", false, "Juan Osorio"),
        Account("496825", "Ahorro", "540,00", true, "Marianela Montalvo"),
    )
    val movements = listOf(
        Movement("1", "2026-12-06 10:15:00", "Transferencia", "478758", "225487", "Corriente", "575,00"),
        Movement("2", "2026-12-05 16:40:12", "Deposito", "225487", "225487", "Corriente", "600,00"),
        Movement("3", "2026-12-04 09:02:30", "Transferencia", "496825", "478758", "Ahorro", "150,00"),
    )
}

/** The four states every screen must show (spec FR-005). Used by the design-review switcher. */
enum class ScreenState(val label: String) { Success("Éxito"), Loading("Cargando"), Empty("Vacío"), Error("Error") }
