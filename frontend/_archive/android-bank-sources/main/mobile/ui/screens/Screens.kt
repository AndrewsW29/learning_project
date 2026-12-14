package com.bank.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bank.mobile.domain.Account
import com.bank.mobile.domain.Client
import com.bank.mobile.domain.Movement
import com.bank.mobile.domain.SampleData
import com.bank.mobile.domain.Validators
import com.bank.mobile.domain.ScreenState
import com.bank.mobile.ui.components.*

@Composable
fun HomeScreen(go: (Route) -> Unit) = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text("Bienvenido a Banco", style = MaterialTheme.typography.headlineSmall)
    Text("Gestione clientes, cuentas y movimientos.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    GroupedList {
        BankListRow("Clientes", "${SampleData.clients.size} registrados") { go(Route.Clients) }
        RowDivider()
        BankListRow("Cuentas", "${SampleData.accounts.size} registradas") { go(Route.Accounts) }
        RowDivider()
        BankListRow("Movimientos", "${SampleData.movements.size} recientes") { go(Route.Movements) }
        RowDivider()
        BankListRow("Reporte", "Estado de cuenta por cliente") { go(Route.Report) }
    }
}

@Composable
fun ClientListScreen(state: ScreenState, go: (Route) -> Unit) = Column(Modifier.padding(16.dp)) {
    StateHost(state, empty = { EmptyState("Aún no hay clientes", "Cree el primer cliente para comenzar.", "Nuevo cliente", Icons.Outlined.Group) { go(Route.ClientForm) } }, content = {
        GroupedList {
            SampleData.clients.forEachIndexed { i, c ->
                if (i > 0) RowDivider()
                BankListRow(c.nombre, "${c.identificacion} · ${c.telefono}", { StatusChip(c.activo) }) { go(Route.ClientDetail(c.id)) }
            }
        }
    })
}

@Composable
fun ClientFormScreen(state: ScreenState, edit: Client? = null, onSave: () -> Unit) = Column(Modifier.padding(16.dp)) {
    if (state == ScreenState.Error) ErrorBanner("No se pudo guardar el cliente. Intente de nuevo.")
    BankField("Nombre", edit?.nombre ?: "", "Nombre completo", validate = Validators::clientNombre)
    BankField("Género", edit?.genero ?: "", "Masculino / Femenino", validate = Validators::clientGenero)
    BankField("Edad", edit?.edad?.toString() ?: "", "32", validate = Validators::clientEdad)
    BankField("Identificación", edit?.identificacion ?: "", "2 a 15 caracteres", validate = Validators::clientIdentificacion)
    BankField("Dirección", edit?.direccion ?: "", validate = Validators::clientDireccion)
    BankField("Teléfono", edit?.telefono ?: "", "098254785", validate = Validators::clientTelefono)
    PrimaryButton(if (edit == null) "Crear cliente" else "Guardar cambios", onClick = onSave)
}

@Composable
fun ClientDetailScreen(id: String, go: (Route) -> Unit) {
    val c = SampleData.clients.first { it.id == id }
    var confirm by remember { mutableStateOf(false) }
    Column(Modifier.padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(c.nombre, style = MaterialTheme.typography.headlineSmall); StatusChip(c.activo)
        }
        KeyValue("Identificación", c.identificacion); KeyValue("Género", c.genero); KeyValue("Edad", "${c.edad} años")
        KeyValue("Dirección", c.direccion); KeyValue("Teléfono", c.telefono)
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SecondaryButton("Editar") { go(Route.ClientForm) }
            DangerButton("Eliminar", Icons.Outlined.Delete) { confirm = true }
        }
    }
    if (confirm) ConfirmDialog("¿Eliminar cliente?", "Se eliminará a ${c.nombre} (${c.identificacion}).", "Eliminar", { confirm = false; go(Route.Clients) }, { confirm = false })
}

@Composable
fun AccountListScreen(state: ScreenState, go: (Route) -> Unit) = Column(Modifier.padding(16.dp)) {
    StateHost(state, empty = { EmptyState("Aún no hay cuentas", "Cree una cuenta para un cliente.", "Nueva cuenta", Icons.Outlined.AccountBalance) { go(Route.AccountForm) } }, content = {
        GroupedList {
            SampleData.accounts.forEachIndexed { i, a ->
                if (i > 0) RowDivider()
                BankListRow("${a.tipo} · ${a.numero}", "${a.titular} · Saldo ${a.saldo}", { StatusChip(a.activo) }) { go(Route.AccountDetail(a.numero)) }
            }
        }
    })
}

@Composable
fun AccountFormScreen(state: ScreenState, onSave: () -> Unit) = Column(Modifier.padding(16.dp)) {
    if (state == ScreenState.Error) ErrorBanner("No se pudo guardar la cuenta. Intente de nuevo.")
    BankField("Número de cuenta", "", "2 a 20 caracteres", validate = Validators::accountNumero)
    BankField("Tipo de cuenta", "", "Ahorro / Corriente", validate = Validators::accountTipo)
    BankField("Saldo inicial", "", "0,00", validate = Validators::amount)
    BankField("Titular", "", "Nombre del cliente")
    PrimaryButton("Crear cuenta", onClick = onSave)
}

@Composable
fun AccountDetailScreen(numero: String, go: (Route) -> Unit) {
    val a = SampleData.accounts.first { it.numero == numero }
    var confirm by remember { mutableStateOf(false) }
    Column(Modifier.padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Cuenta ${a.numero}", style = MaterialTheme.typography.headlineSmall); StatusChip(a.activo)
        }
        KeyValue("Tipo", a.tipo); KeyValue("Saldo", a.saldo); KeyValue("Titular", a.titular)
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PrimaryButton("Nuevo movimiento", Icons.Outlined.SwapHoriz) { go(Route.NewMovement) }
            DangerButton("Eliminar", Icons.Outlined.Delete) { confirm = true }
        }
    }
    if (confirm) ConfirmDialog("¿Eliminar cuenta?", "Se eliminará la cuenta ${a.numero} de ${a.titular}.", "Eliminar", { confirm = false; go(Route.Accounts) }, { confirm = false })
}

@Composable
fun MovementListScreen(state: ScreenState, go: (Route) -> Unit) = Column(Modifier.padding(16.dp)) {
    StateHost(state, empty = { EmptyState("Aún no hay movimientos", "Registre un depósito o una transferencia.", "Nuevo movimiento", Icons.Outlined.SwapHoriz) { go(Route.NewMovement) } }, content = {
        GroupedList {
            SampleData.movements.forEachIndexed { i, m ->
                if (i > 0) RowDivider()
                BankListRow("${m.tipo} · ${m.valor}", "${m.fecha} · ${m.origen} → ${m.receptora}") { go(Route.MovementDetail(m.id)) }
            }
        }
    })
}

@Composable
fun NewMovementScreen(state: ScreenState, onSave: () -> Unit) = Column(Modifier.padding(16.dp)) {
    if (state == ScreenState.Error) ErrorBanner("Saldo insuficiente o servicio no disponible. Sus datos no se han perdido.")
    BankField("Tipo de movimiento", "", "Deposito / Transferencia", validate = Validators::movementTipo)
    BankField("Cuenta origen", "", "Número de cuenta", validate = Validators::accountNumero)
    BankField("Cuenta receptora", "", "Número de cuenta", validate = Validators::receptora)
    BankField("Valor", "", "0,00", validate = Validators::amount)
    PrimaryButton("Registrar movimiento", onClick = onSave)
}

@Composable
fun MovementDetailScreen(id: String) {
    val m: Movement = SampleData.movements.first { it.id == id }
    Column(Modifier.padding(16.dp)) {
        Text(m.tipo, style = MaterialTheme.typography.headlineSmall)
        KeyValue("Fecha", m.fecha); KeyValue("Cuenta origen", m.origen)
        KeyValue("Cuenta receptora", "${m.receptora} (${m.tipoReceptora})"); KeyValue("Valor", m.valor)
    }
}

@Composable
fun ReportScreen(state: ScreenState) = Column(Modifier.padding(16.dp)) {
    BankField("Cliente", "Marianela Montalvo")
    BankField("Rango de fechas", "2026-12-01 a 2026-12-07", hint = "Formato AAAA-MM-DD")
    StateHost(state, empty = { EmptyState("Sin movimientos en el rango", "Pruebe con otro rango de fechas.", "Cambiar fechas", Icons.Outlined.SwapHoriz) }, content = {
        GroupedList {
            SampleData.accounts.filter { it.titular == "Marianela Montalvo" }.forEachIndexed { i, a ->
                if (i > 0) RowDivider()
                BankListRow("${a.tipo} · ${a.numero}", "Saldo ${a.saldo}", { StatusChip(a.activo) })
            }
        }
        SecondaryButton("Descargar PDF", Icons.Outlined.Download) {}
    })
}

@Composable
fun ServiceUnavailableScreen(offline: Boolean = false, onRetry: () -> Unit) = ErrorState(offline, onRetry)
