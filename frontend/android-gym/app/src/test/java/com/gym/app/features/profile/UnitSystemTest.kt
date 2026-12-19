package com.gym.app.features.profile

import org.junit.Assert.assertEquals
import org.junit.Test

class UnitSystemTest {
    @Test
    fun convertsWeightBothWays() {
        assertEquals(186.7, UnitSystem.kgToLb(84.7), 0.0)
        assertEquals(84.7, UnitSystem.lbToKg(186.7), 0.0)
    }

    @Test
    fun convertsLengthBothWays() {
        assertEquals(70.1, UnitSystem.cmToInches(178.0), 0.0)
        assertEquals(177.8, UnitSystem.inchesToCm(70.0), 0.0)
    }

    @Test
    fun formatsInTheChosenSystem() {
        assertEquals("84.7 kg", UnitSystem.METRIC.formatWeight(84.7))
        assertEquals("186.7 lb", UnitSystem.IMPERIAL.formatWeight(84.7))
        assertEquals("178 cm", UnitSystem.METRIC.formatHeight(178.0))
        assertEquals("5 ft 10 in", UnitSystem.IMPERIAL.formatHeight(178.0))
        assertEquals(UnitSystem.METRIC, UnitSystem.fromCode(null))
    }
}
