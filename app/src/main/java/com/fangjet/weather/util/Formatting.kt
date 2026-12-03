package com.fangjet.weather.util

// Plain formatting shared by the screens and the notifications.

/**
 * A clock time as the hour labels read it: "3 PM" on the hour, otherwise "2:30 PM", so a time from
 * the 15-minute forecast sits beside the hourly ones ("Good until 3 PM", "Good again 2:45 to 5 PM").
 */
fun formatClockTime(
    epochSeconds: Long,
    utcOffsetSeconds: Int,
): String {
    val local = java.time.Instant
        .ofEpochSecond(epochSeconds)
        .atZone(java.time.ZoneOffset.ofTotalSeconds(utcOffsetSeconds))
    if (local.minute != 0) return formatEpochTime(epochSeconds, utcOffsetSeconds)
    return local.format(
        java.time.format.DateTimeFormatter
            .ofPattern("h a"),
    )
}

/**
 * A chance of rain as shown: nothing under 10%, where it's noise (most dry hours forecast 1%), and
 * otherwise to the nearest 10%, like Apple and Google Weather, since the forecast isn't more precise.
 */
fun displayedRainChance(percent: Int): Int? = if (percent < 10) null else (percent + 5) / 10 * 10

fun formatEpochTime(
    epochSeconds: Long,
    utcOffsetSeconds: Int,
): String {
    val localTime = java.time.Instant
        .ofEpochSecond(epochSeconds)
        .atZone(java.time.ZoneOffset.ofTotalSeconds(utcOffsetSeconds))
        .toLocalTime()
    return localTime.format(
        java.time.format.DateTimeFormatter
            .ofPattern("h:mm a"),
    )
}

/** A speed that would show as 0 (whole mph, or m/s to one decimal): written as a plain 0, with no direction. */
fun isCalmWind(
    speed: Double,
    units: com.fangjet.weather.domain.WeatherUnits,
): Boolean = speed < (if (units == com.fangjet.weather.domain.WeatherUnits.IMPERIAL) 0.5 else 0.05)

/** The compass point a wind comes from, 0 (N) to 7 (NW) clockwise; indexes `R.array.compass_points_spoken`. */
fun windDirectionIndex(deg: Int): Int = ((deg + 22) / 45) % 8
