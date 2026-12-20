package com.fangjet.weather.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class WeatherUnitsTest {

    @Suppress("DEPRECATION")
    @Test
    fun `US and territories use imperial`() {
        assertEquals(WeatherUnits.IMPERIAL, weatherUnitsFromLocale(Locale.US))
        assertEquals(WeatherUnits.IMPERIAL, weatherUnitsFromLocale(Locale("en", "PR")))
        assertEquals(WeatherUnits.IMPERIAL, weatherUnitsFromLocale(Locale("en", "GU")))
    }

    @Test
    fun `UK and others use metric`() {
        assertEquals(WeatherUnits.METRIC, weatherUnitsFromLocale(Locale.UK))
        assertEquals(WeatherUnits.METRIC, weatherUnitsFromLocale(Locale.CANADA))
        assertEquals(WeatherUnits.METRIC, weatherUnitsFromLocale(Locale.GERMANY))
    }
}
