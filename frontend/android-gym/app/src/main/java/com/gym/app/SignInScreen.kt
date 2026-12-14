package com.gym.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gym.app.designsystem.GymColors
import com.gym.app.designsystem.GymTextSize
import com.gym.app.designsystem.MinTouchTarget

@Composable
fun SignInScreen(
    message: String?,
    onSignIn: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Gym", fontSize = GymTextSize.LargeTitle)
        Text("Sign in to see your plan.", color = GymColors.Secondary)
        Button(onClick = onSignIn, modifier = Modifier.heightIn(min = MinTouchTarget)) { Text("Sign in") }
        message?.let { Text(it, color = GymColors.SafetyText, fontSize = GymTextSize.Footnote) }
    }
}
