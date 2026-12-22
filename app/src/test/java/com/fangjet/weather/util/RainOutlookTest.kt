package com.fangjet.weather.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

/** How the card writes the shared rules' rounded rain amounts. The rules themselves are tested in sunny-misty-shared. */
class RainOutlookTest {
    @Test
    fun `amounts use the locale's decimal separator`() {
        assertEquals("2,5", RainAmount(2.5, 1).formatted(Locale.GERMANY))
        assertEquals("2.5", RainAmount(2.5, 1).formatted(Locale.US))
    }

    @Test
    fun `amounts keep exactly their decimals`() {
        assertEquals("12", RainAmount(12.0, 0).formatted(Locale.US))
        assertEquals("10.0", RainAmount(10.0, 1).formatted(Locale.US))
        assertEquals("0.25", RainAmount(0.25, 2).formatted(Locale.US))
    }
}
