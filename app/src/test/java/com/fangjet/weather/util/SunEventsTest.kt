package com.fangjet.weather.util

import com.fangjet.weather.domain.CurrentWeather
import com.fangjet.weather.domain.DayForecast
import com.fangjet.weather.domain.HourlySlot
import com.fangjet.weather.domain.WeatherUnits
import com.fangjet.weather.ui.formatShortEpochTime
import org.junit.Assert.assertEquals
import org.junit.Test

/** Same cases as iOS's `SunEventsTests`. */
class SunEventsTest {

    // 2024-01-01T00:00:00Z; the slots and sun times here are in UTC.
    private val dayStart = 1_704_067_200L

    private fun at(
        hour: Int,
        minute: Int = 0,
    ) = dayStart + hour * 3600L + minute * 60L

    @Test
    fun `the time is short on the strip and in full for TalkBack`() {
        assertEquals("6:50", formatShortEpochTime(at(18, 50), 0))
        assertEquals("6:50 PM", formatEpochTime(at(18, 50), 0))
        assertEquals("6:05", formatShortEpochTime(at(6, 5), 0))
    }

    private fun ids(items: List<HourlyStripItem>) =
        items.map { item ->
            when (item) {
                is HourlyStripItem.Hour -> ((item.slot.epochSeconds!! - dayStart) / 3600).toString()
                is HourlyStripItem.Sun -> if (item.event.sunrise) "sunrise" else "sunset"
            }
        }

    private fun slots(hours: IntRange) = hours.map { slot(at(it)) }

    private fun slot(epochSeconds: Long) =
        HourlySlot(
            timeLabel = epochSeconds.toString(),
            iconCode = "01d",
            description = "clear",
            temperature = 20.0,
            feelsLike = 20.0,
            windSpeed = 2.0,
            windDeg = 0,
            humidity = 60,
            pressure = 1010,
            units = WeatherUnits.METRIC,
            epochSeconds = epochSeconds,
        )

    private fun day(
        sunrise: Long?,
        sunset: Long?,
    ) = DayForecast(
        dateLabel = "day",
        conditionMain = "Clear",
        description = "Clear",
        iconCode = "01d",
        temperature = 20.0,
        feelsLike = 20.0,
        tempMin = 10.0,
        tempMax = 25.0,
        units = WeatherUnits.METRIC,
        sunriseEpoch = sunrise,
        sunsetEpoch = sunset,
    )

    private fun reading(
        sunrise: Long?,
        sunset: Long?,
    ) = CurrentWeather(
        cityName = "Here",
        conditionMain = "Clear",
        description = "Clear",
        iconCode = "01d",
        temperature = 20.0,
        feelsLike = 20.0,
        tempMin = 10.0,
        tempMax = 25.0,
        humidityPercent = 60,
        pressureHpa = 1010,
        windSpeed = 2.0,
        windDeg = 0,
        visibilityMeters = null,
        cloudPercent = 0,
        units = WeatherUnits.METRIC,
        sunriseEpoch = sunrise,
        sunsetEpoch = sunset,
        utcOffsetSeconds = 0,
    )
}
