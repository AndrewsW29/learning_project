package com.bank.mobile.ui.screens

import com.bank.mobile.ui.navigation.Tab

sealed class Route(val title: String, val tab: Tab?, val isTab: Boolean = false, val fab: Pair<String, Route>? = null) {
    data object Home : Route("Banco", Tab.Inicio, true)
    data object Clients : Route("Clientes", Tab.Clientes, true, "Nuevo cliente" to ClientForm)
    data object ClientForm : Route("Cliente", Tab.Clientes)
    data class ClientDetail(val id: String) : Route("Detalle del cliente", Tab.Clientes)
    data object Accounts : Route("Cuentas", Tab.Cuentas, true, "Nueva cuenta" to AccountForm)
    data object AccountForm : Route("Cuenta", Tab.Cuentas)
    data class AccountDetail(val numero: String) : Route("Detalle de la cuenta", Tab.Cuentas)
    data object Movements : Route("Movimientos", Tab.Movimientos, true, "Nuevo movimiento" to NewMovement)
    data object NewMovement : Route("Nuevo movimiento", Tab.Movimientos)
    data class MovementDetail(val id: String) : Route("Detalle del movimiento", Tab.Movimientos)
    data object Report : Route("Reporte", Tab.Reporte, true)
    data object Unavailable : Route("Servicio no disponible", null)
}
