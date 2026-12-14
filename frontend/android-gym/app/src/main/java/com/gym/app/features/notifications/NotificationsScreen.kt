package com.gym.app.features.notifications

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gym.app.designsystem.ChipKind
import com.gym.app.designsystem.GymColors
import com.gym.app.designsystem.GymTextSize
import com.gym.app.designsystem.MinTouchTarget
import com.gym.app.designsystem.StatusChip
import com.gym.app.designsystem.ViewStateHost
import kotlinx.coroutines.launch

@Composable
fun NotificationsScreen(viewModel: NotificationsViewModel) {
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        ViewStateHost(state, onRetry = {
            scope.launch { viewModel.load() }
        }, emptyMessage = "You are all caught up.") { items ->
            Column {
                items.forEach { item ->
                    Column(
                        Modifier.fillMaxWidth().heightIn(min = MinTouchTarget)
                            .clickable { scope.launch { viewModel.markRead(item.id) } }
                            .padding(vertical = 8.dp),
                    ) {
                        Text(item.title)
                        Text(item.body, color = GymColors.Secondary, fontSize = GymTextSize.Subhead)
                        if (item.isUnread) StatusChip(ChipKind.INFO, "New")
                    }
                }
                Button(
                    onClick = { scope.launch { viewModel.markAllRead() } },
                    modifier = Modifier.heightIn(min = MinTouchTarget),
                ) {
                    Text("Mark all as read")
                }
            }
        }
    }
}
