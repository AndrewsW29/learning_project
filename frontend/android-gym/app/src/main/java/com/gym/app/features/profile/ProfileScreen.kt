package com.gym.app.features.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gym.app.designsystem.ChipKind
import com.gym.app.designsystem.GymColors
import com.gym.app.designsystem.GymTextSize
import com.gym.app.designsystem.MinTouchTarget
import com.gym.app.designsystem.StatusChip
import com.gym.app.designsystem.ViewStateHost
import kotlinx.coroutines.launch

/** Profile and settings with a units toggle (board: android-profile). */
@Composable
fun ProfileScreen(viewModel: ProfileViewModel) {
    val state by viewModel.state.collectAsState()
    val form by viewModel.form.collectAsState()
    val problem by viewModel.problem.collectAsState()
    val saved by viewModel.saved.collectAsState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { viewModel.load() }
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ViewStateHost(
            state,
            onRetry = { scope.launch { viewModel.load() } },
            emptyMessage = "No profile found.",
        ) { me ->
            OutlinedTextField(
                form.fullName,
                { v -> viewModel.edit { it.copy(fullName = v) } },
                label = { Text("Full name") },
            )
            OutlinedTextField(
                form.preferredName,
                { v -> viewModel.edit { it.copy(preferredName = v) } },
                label = { Text("Preferred name") },
            )
            OutlinedTextField(form.phone, { v -> viewModel.edit { it.copy(phone = v) } }, label = { Text("Phone") })
            if (me.roleSummary.isNotEmpty()) StatusChip(ChipKind.INFO, me.roleSummary)
            Text("Units")
            Text(
                "Stored values stay metric; this only changes what you see.",
                color = GymColors.Secondary,
                fontSize = GymTextSize.Footnote,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UnitSystem.entries.forEach { unit ->
                    FilterChip(
                        selected = form.units == unit,
                        onClick = { viewModel.edit { it.copy(units = unit) } },
                        label = { Text(unit.title) },
                        modifier = Modifier.heightIn(min = MinTouchTarget),
                    )
                }
            }
            problem?.let {
                Text(
                    it,
                    color = GymColors.SafetyText,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                )
            }
            if (saved) {
                Text(
                    "Saved.",
                    color = GymColors.OnTrackText,
                    modifier =
                        Modifier.semantics {
                            liveRegion = LiveRegionMode.Polite
                        },
                )
            }
            Button(
                onClick = { scope.launch { viewModel.save() } },
                modifier = Modifier.fillMaxWidth().heightIn(min = MinTouchTarget),
            ) { Text("Save changes") }
        }
    }
}
