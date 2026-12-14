package com.gym.app.designsystem

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class TokensTest {
    @Test
    fun accentMatchesTheDesignLanguage() {
        assertEquals(Color(0xFF0A6CE0), GymColors.Accent)
    }

    @Test
    fun statusTextUsesTheDarkPairNotTheBrightFill() {
        assertEquals(Color(0xFF17692F), GymColors.OnTrackText)
        assertEquals(Color(0xFF34C759), GymColors.OnTrack)
    }

    @Test
    fun touchTargetIs48dp() {
        assertEquals(48f, MinTouchTarget.value, 0f)
    }
}
