package com.gym.app.designsystem

import com.gym.app.core.api.ApiError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RingLabelTest {
    @Test
    fun pairsTheRingWithItsNumber() {
        assertEquals("956 of 2,238 kcal", RingLabel.text(956, 2238, "kcal"))
    }

    @Test
    fun progressStaysBetweenZeroAndOne() {
        assertEquals(0.5f, RingLabel.progress(1119, 2238), 0.001f)
        assertEquals(1f, RingLabel.progress(3000, 2238), 0f)
        assertEquals(0f, RingLabel.progress(10, 0), 0f)
    }
}

class ChipKindTest {
    @Test
    fun everyKindHasASymbolSoColourIsNeverTheOnlySignal() {
        ChipKind.entries.forEach { assertTrue(it.symbol.isNotEmpty()) }
    }
}

class ViewStateTest {
    @Test
    fun anEmptyListIsEmptyNotSuccess() {
        assertEquals(ViewState.Empty, ViewState.fromList(emptyList<Int>()))
    }

    @Test
    fun aListWithItemsIsSuccess() {
        assertEquals(ViewState.Success(listOf(1, 2)), ViewState.fromList(listOf(1, 2)))
    }

    @Test
    fun anErrorKeepsItsMessageAndRequestId() {
        val state = ViewState.Error(ApiError.Server("req_9"))

        assertEquals("Something went wrong. Try again.", state.message)
        assertEquals("req_9", state.requestId)
        assertNull(ViewState.Error(ApiError.Network).requestId)
    }
}
