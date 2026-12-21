package com.fangjet.weather.util

import kotlinx.datetime.toJavaLocalDate
import java.time.format.DateTimeFormatter

// What the shared rules leave to the app: the words and the locale-bound formats.

/**
 * The rain or snow the 15-minute forecast has falling now, as the reading's description ("light
 * rain"), in the same English as the conditions this app shows from the forecast.
 */
fun RainNow.description(): String = "${intensity.name.lowercase()} ${if (snow) "snow" else "rain"}"

/**
 * The label a day had in forecasts cached before hours had timestamps, as `ForecastAggregator`
 * wrote it ("Tue, Nov 4" in the phone's locale), so the shared rules can still find today in one.
 */
fun legacyDayLabel(
    epochSeconds: Long,
    utcOffsetSeconds: Int,
): String = localDate(epochSeconds, utcOffsetSeconds).toJavaLocalDate().format(DateTimeFormatter.ofPattern("EEE, MMM d"))

private val NUMBER_BEFORE_UNIT = Regex("""(\d)[ \u202F](?=°|%|mph\b|m/s|km\b|mi\b|m\b|AM\b|PM\b)""")

/**
 * Joins each number to its unit with a no-break space, so large text never leaves "°F", "mph" or
 * "PM" stranded on a line of its own. A time formatter's narrow no-break space before AM/PM is
 * replaced too, as on iOS, where SwiftUI still wraps at it.
 */
fun keepUnitsTogether(text: String): String = text.replace(NUMBER_BEFORE_UNIT, "$1\u00A0")
