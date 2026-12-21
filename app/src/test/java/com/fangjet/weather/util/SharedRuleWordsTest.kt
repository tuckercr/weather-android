package com.fangjet.weather.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

/** The words and formats this app adds to the shared rules. */
class SharedRuleWordsTest {
    @Test
    fun `rain now is worded as the reading's description`() {
        assertEquals("light rain", RainNow(snow = false, intensity = RainIntensity.LIGHT).description())
        assertEquals("heavy snow", RainNow(snow = true, intensity = RainIntensity.HEAVY).description())
    }

    @Test
    fun `the legacy day label is the one ForecastAggregator wrote`() {
        val default = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            // Tue 4 Nov 2025, noon UTC.
            assertEquals("Tue, Nov 4", legacyDayLabel(1_762_257_600L, 0))
        } finally {
            Locale.setDefault(default)
        }
    }

    @Test
    fun `numbers keep their units on the same line`() {
        assertEquals("Actual 56.3\u00A0°F", keepUnitsTogether("Actual 56.3 °F"))
        assertEquals("3.4\u00A0mph", keepUnitsTogether("3.4 mph"))
        assertEquals("5.0\u00A0m/s", keepUnitsTogether("5.0 m/s"))
        assertEquals("Clear · Good visibility, 4\u00A0mi", keepUnitsTogether("Clear · Good visibility, 4 mi"))
        assertEquals("800\u00A0m", keepUnitsTogether("800 m"))
        assertEquals("6:45\u00A0PM", keepUnitsTogether("6:45 PM"))
        assertEquals("7:53\u00A0AM", keepUnitsTogether("7:53\u202FAM"))
        // Words after numbers are left alone.
        assertEquals("2 h 15 min left", keepUnitsTogether("2 h 15 min left"))
    }
}
