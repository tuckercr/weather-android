package com.fangjet.weather.util

import com.fangjet.weather.domain.TimeLabel

// Plain formatting shared by the screens and the notifications. How values are rounded for
// display (rain chance, calm wind, compass point) is in the shared rules' util/Displayed.kt.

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

/** A time the walk card names: an hour's own label, or a time from the 15-minute forecast written like one. */
fun TimeLabel.text(): String =
    when (this) {
        is TimeLabel.Slot -> label
        is TimeLabel.Clock -> formatClockTime(epochSeconds, utcOffsetSeconds)
    }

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
