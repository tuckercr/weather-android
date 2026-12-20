package com.fangjet.weather.domain

import com.fangjet.weather.data.remote.OpenWeatherApi.Companion.UNITS_IMPERIAL
import com.fangjet.weather.data.remote.OpenWeatherApi.Companion.UNITS_METRIC
import java.util.Locale

// WeatherUnits is shared with iOS (tuckercr/sunny-misty-shared); these are Android's own.

/** OpenWeather's `units` query value. */
val WeatherUnits.units: String
    get() = when (this) {
        WeatherUnits.METRIC -> UNITS_METRIC
        WeatherUnits.IMPERIAL -> UNITS_IMPERIAL
    }

/**
 * Fallback when regional temperature preference is unavailable (pre-API 34) or not
 * Celsius/Fahrenheit (e.g. Kelvin, default): United States and its territories → imperial;
 * otherwise metric. Uses [Locale.getCountry] from the app's primary locale.
 */
fun weatherUnitsFromLocale(locale: Locale): WeatherUnits {
    val c = locale.country.uppercase(Locale.ROOT)
    val imperialCountries = setOf("US", "PR", "GU", "VI", "AS", "MP", "UM")
    return if (c in imperialCountries) WeatherUnits.IMPERIAL else WeatherUnits.METRIC
}
