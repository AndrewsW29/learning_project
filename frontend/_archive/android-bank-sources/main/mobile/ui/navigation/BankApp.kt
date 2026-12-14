package com.bank.mobile.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bank.mobile.core.designsystem.BankTheme
import com.bank.mobile.domain.SampleData
import com.bank.mobile.domain.ScreenState
import com.bank.mobile.ui.screens.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankApp() = BankTheme {
    val stack = remember { mutableStateListOf<Route>(Route.Home) }
    var state by remember { mutableStateOf(ScreenState.Success) }
    val route = stack.last()
    val go: (Route) -> Unit = { r -> if (r.isTab) { stack.clear(); stack.add(r) } else stack.add(r); state = ScreenState.Success }
    BackHandler(stack.size > 1) { stack.removeLast() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(route.title) },
                navigationIcon = { if (stack.size > 1) IconButton({ stack.removeLast() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Volver") } },
            )
        },
        floatingActionButton = {
            route.fab?.let { (label, target) -> ExtendedFloatingActionButton({ go(target) }, icon = { Icon(Icons.Outlined.Add, null) }, text = { Text(label) }) }
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(selected = route.tab == t, onClick = { go(t.route) }, icon = { Icon(t.icon, null) }, label = { Text(t.label) })
                }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            // Design-review switcher: shows each of the four states (FR-005).
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                ScreenState.entries.forEach { s -> FilterChip(selected = state == s, onClick = { state = s }, label = { Text(s.label) }) }
            }
            when (route) {
                Route.Home -> HomeScreen(go)
                Route.Clients -> ClientListScreen(state, go)
                Route.ClientForm -> ClientFormScreen(state) { stack.removeLast() }
                is Route.ClientDetail -> ClientDetailScreen(route.id, go)
                Route.Accounts -> AccountListScreen(state, go)
                Route.AccountForm -> AccountFormScreen(state) { stack.removeLast() }
                is Route.AccountDetail -> AccountDetailScreen(route.numero, go)
                Route.Movements -> MovementListScreen(state, go)
                Route.NewMovement -> NewMovementScreen(state) { stack.removeLast() }
                is Route.MovementDetail -> MovementDetailScreen(route.id)
                Route.Report -> ReportScreen(state)
                Route.Unavailable -> ServiceUnavailableScreen { stack.removeLast() }
            }
        }
    }
}

enum class Tab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val route: Route) {
    Inicio("Inicio", Icons.Outlined.Home, Route.Home),
    Clientes("Clientes", Icons.Outlined.Group, Route.Clients),
    Cuentas("Cuentas", Icons.Outlined.AccountBalance, Route.Accounts),
    Movimientos("Movimientos", Icons.Outlined.SwapHoriz, Route.Movements),
    Reporte("Reporte", Icons.Outlined.Assessment, Route.Report),
}
