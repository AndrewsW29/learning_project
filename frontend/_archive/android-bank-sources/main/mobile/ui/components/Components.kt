package com.bank.mobile.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bank.mobile.core.designsystem.successColor
import com.bank.mobile.domain.ScreenState

@Composable
fun StatusChip(active: Boolean) {
    val color = if (active) successColor() else MaterialTheme.colorScheme.error
    Surface(shape = RoundedCornerShape(999.dp), color = Color.Transparent, border = BorderStroke(1.dp, color)) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (active) Icons.Outlined.CheckCircle else Icons.Outlined.Warning, null, tint = color, modifier = Modifier.size(14.dp))
            Spacer(Modifier.size(4.dp))
            Text(if (active) "Activo" else "Inactivo", color = color, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun BankListRow(title: String, subtitle: String, trailing: @Composable (() -> Unit)? = null, onClick: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp).height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        trailing?.invoke()
        Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun GroupedList(content: @Composable () -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceVariant) { Column { content() } }
}

@Composable
fun RowDivider() = HorizontalDivider(color = MaterialTheme.colorScheme.outline)

@Composable
fun KeyValue(key: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(key, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End, modifier = Modifier.padding(start = 16.dp))
    }
}

@Composable
fun SectionTitle(text: String) = Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp))

@Composable
fun PrimaryButton(label: String, icon: ImageVector? = null, onClick: () -> Unit) =
    Button(onClick = onClick, modifier = Modifier.height(48.dp)) {
        icon?.let { Icon(it, null, Modifier.size(18.dp)); Spacer(Modifier.size(8.dp)) }
        Text(label)
    }

@Composable
fun SecondaryButton(label: String, icon: ImageVector? = null, onClick: () -> Unit) =
    OutlinedButton(onClick = onClick, modifier = Modifier.height(48.dp)) {
        icon?.let { Icon(it, null, Modifier.size(18.dp)); Spacer(Modifier.size(8.dp)) }
        Text(label)
    }

@Composable
fun DangerButton(label: String, icon: ImageVector? = null, onClick: () -> Unit) =
    Button(onClick = onClick, modifier = Modifier.height(48.dp), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError)) {
        icon?.let { Icon(it, null, Modifier.size(18.dp)); Spacer(Modifier.size(8.dp)) }
        Text(label)
    }

/** Visible label, validation on blur, error clears as soon as the value is valid (FR-003). */
@Composable
fun BankField(label: String, initial: String = "", placeholder: String = "", hint: String? = null, forcedError: String? = null, validate: (String) -> String? = { null }) {
    var text by rememberSaveable(initial) { mutableStateOf(initial) }
    var touched by remember { mutableStateOf(false) }
    val error = forcedError ?: if (touched) validate(text) else null
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        OutlinedTextField(
            value = text, onValueChange = { text = it }, singleLine = true, isError = error != null,
            placeholder = { Text(placeholder) },
            modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && text.isNotEmpty()) touched = true },
            supportingText = { (error ?: hint)?.let { Text(it) } },
        )
    }
}

@Composable
fun ErrorBanner(text: String) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 16.dp).border(1.dp, MaterialTheme.colorScheme.error, MaterialTheme.shapes.small).padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Icons.Outlined.ErrorOutline, null, tint = MaterialTheme.colorScheme.error)
        Spacer(Modifier.size(8.dp))
        Text(text, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
fun SkeletonList(rows: Int = 4) {
    Column(Modifier.semantics { contentDescription = "Cargando" }, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(rows) {
            Column(Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.large).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth().height(14.dp).background14())
                Box(Modifier.fillMaxWidth(0.6f).height(14.dp).background14())
                Box(Modifier.fillMaxWidth(0.3f).height(14.dp).background14())
            }
        }
    }
}

@Composable
private fun Modifier.background14(): Modifier = this.background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(7.dp))

@Composable
fun EmptyState(title: String, text: String, cta: String, icon: ImageVector, onCta: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        PrimaryButton(cta, onClick = onCta)
    }
}

@Composable
fun ErrorState(offline: Boolean = false, onRetry: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(if (offline) Icons.Outlined.WifiOff else Icons.Outlined.Warning, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.error)
        Text(if (offline) "Sin conexión" else "Servicio no disponible", style = MaterialTheme.typography.titleMedium)
        Text(
            if (offline) "Revise su conexión a internet e intente de nuevo." else "No pudimos conectar con el servicio. Sus datos no se han perdido.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        PrimaryButton("Reintentar", Icons.Outlined.Refresh, onRetry)
    }
}

/** Dialog that names the item being deleted (FR-004). */
@Composable
fun ConfirmDialog(title: String, itemText: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text("$itemText Esta acción no se puede deshacer.") },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel, color = MaterialTheme.colorScheme.error) } },
    )
}

/** Renders the matching state: skeleton, empty, error or the content (design pages: Éxito, Cargando, Vacío, Error). */
@Composable
fun StateHost(state: ScreenState, empty: @Composable () -> Unit, content: @Composable () -> Unit, error: @Composable () -> Unit = { ErrorState() }) {
    when (state) {
        ScreenState.Loading -> SkeletonList()
        ScreenState.Empty -> empty()
        ScreenState.Error -> error()
        ScreenState.Success -> content()
    }
}
