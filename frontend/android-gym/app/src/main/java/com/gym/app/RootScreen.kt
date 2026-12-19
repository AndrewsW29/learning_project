package com.gym.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.SportsGymnastics
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gym.app.designsystem.GymColors
import com.gym.app.designsystem.MinTouchTarget
import com.gym.app.features.notifications.NotificationsScreen
import com.gym.app.features.notifications.NotificationsViewModel
import com.gym.app.features.profile.ProfileScreen
import com.gym.app.features.profile.ProfileViewModel

private data class Destination(val label: String, val icon: ImageVector)

private val destinations =
    listOf(
        Destination("Today", Icons.Filled.Home),
        Destination("Workout", Icons.Filled.SportsGymnastics),
        Destination("Nutrition", Icons.Filled.Restaurant),
    )

/** Bottom navigation shell: Today, Workout, Nutrition (the boards that exist for Android). */
@Composable
fun RootScreen(
    notifications: NotificationsViewModel,
    profile: ProfileViewModel,
) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        topBar = { TopActions(notifications, profile) },
        bottomBar = {
            NavigationBar {
                destinations.forEachIndexed { index, destination ->
                    NavigationBarItem(
                        selected = selected == index,
                        onClick = { selected = index },
                        icon = { Icon(destination.icon, contentDescription = destination.label) },
                        label = { Text(destination.label) },
                    )
                }
            }
        },
        containerColor = GymColors.Background,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            Text(destinations[selected].label, color = GymColors.Secondary)
        }
    }
}

/** Top bar actions: profile and settings, and the notification bell. */
@Composable
private fun TopActions(
    notifications: NotificationsViewModel,
    profile: ProfileViewModel,
) {
    var profileOpen by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = { profileOpen = true }, modifier = Modifier.heightIn(min = MinTouchTarget)) {
            Text("Profile")
        }
        NotificationsBell(notifications)
    }
    if (profileOpen) {
        AlertDialog(
            onDismissRequest = { profileOpen = false },
            confirmButton = { TextButton(onClick = { profileOpen = false }) { Text("Close") } },
            title = { Text("Profile") },
            text = { Column { ProfileScreen(profile) } },
        )
    }
}

/** Bell with the unread count; opens the list. */
@Composable
private fun NotificationsBell(viewModel: NotificationsViewModel) {
    var open by remember { mutableStateOf(false) }
    val state by viewModel.state.collectAsState()
    LaunchedEffect(Unit) { viewModel.load() }
    val unread = remember(state) { viewModel.unreadCount() }
    Row {
        TextButton(
            onClick = { open = true },
            modifier =
                Modifier.heightIn(min = MinTouchTarget).semantics {
                    contentDescription = NotificationsViewModel.bellLabel(unread)
                },
        ) { Text(if (unread > 0) "🔔 $unread" else "🔔") }
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            confirmButton = { TextButton(onClick = { open = false }) { Text("Close") } },
            title = { Text("Notifications") },
            text = { Column { NotificationsScreen(viewModel) } },
        )
    }
}
