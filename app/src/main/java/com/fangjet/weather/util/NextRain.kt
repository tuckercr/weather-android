package com.fangjet.weather.util

import com.fangjet.weather.domain.CurrentWeather
import com.fangjet.weather.domain.DayForecast
import com.fangjet.weather.domain.QuarterHour
import com.fangjet.weather.domain.isPrecipitating

// "Rain starting around 3:15 PM": the one line under the top card when rain or snow is due in the
// next 2 hours. Same rules as iOS's Utilities/NextRain.swift.

/** What the next 2 hours hold, for the line under the top card. [snow] when it falls as snow. */
sealed interface NextRain {
    val snow: Boolean

    data class Starting(
        val epochSeconds: Long,
        override val snow: Boolean,
    ) : NextRain

    data class Stopping(
        val epochSeconds: Long,
        override val snow: Boolean,
    ) : NextRain

    /** Falling now and for the whole 2 hours. */
    data class Continuing(
        override val snow: Boolean,
    ) : NextRain
}

private const val QUARTER_HOUR_SECONDS = 15 * 60L

/** 2 hours ahead, in 15-minute steps. */
private const val QUARTERS_AHEAD = 8

/** How far the 15-minute forecast is read ahead: 2 hours. */
internal const val NEXT_RAIN_LOOKAHEAD_SECONDS = QUARTERS_AHEAD * QUARTER_HOUR_SECONDS

/** Fewer than this many quarters left (a forecast cached for hours) says too little to go on. */
private const val MIN_QUARTERS = 4

/** 0.1 mm in 15 minutes (0.4 mm an hour): drizzle you'd notice. Less is noise. */
private const val WET_MM = 0.1

private val QuarterHour.wet: Boolean get() = precipitationMm >= WET_MM

/**
 * The next 2 hours from the quarter in progress: when rain starts, or when it stops (dry for at
 * least 30 minutes, so a short gap in a shower doesn't count), or that it keeps on. Null when it's
 * dry throughout, or when too little of the forecast is left.
 */
fun nextRain(
    quarters: List<QuarterHour>,
    nowEpochSeconds: Long,
): NextRain? {
    val ahead = quartersAhead(quarters, nowEpochSeconds) ?: return null
    if (!ahead.first().wet) {
        val start = ahead.firstOrNull { it.wet } ?: return null
        return NextRain.Starting(start.epochSeconds, start.snowfallCm > 0)
    }
    val snow = ahead.first().snowfallCm > 0
    val stop = ahead.indices.drop(1).firstOrNull { i -> !ahead[i].wet && ahead.getOrNull(i + 1)?.wet != true }
    return if (stop == null) NextRain.Continuing(snow) else NextRain.Stopping(ahead[stop].epochSeconds, snow)
}

/** The next 2 hours from the quarter in progress, or null when too little of the forecast is left. */
private fun quartersAhead(
    quarters: List<QuarterHour>,
    nowEpochSeconds: Long,
): List<QuarterHour>? =
    quarters
        .filter { it.epochSeconds + QUARTER_HOUR_SECONDS > nowEpochSeconds }
        .take(QUARTERS_AHEAD)
        .takeIf { it.size >= MIN_QUARTERS }

/**
 * The quarter in progress by the 15-minute forecast, when there's enough of it to go on (as for
 * [nextRain]): null otherwise, as for cities on the OpenWeatherMap forecast, which has none. The
 * 15-minute forecast is what the next-rain line reads, so it has the last word on whether it's
 * raining now: the hourly chance covers the whole hour, and the reading can lag a shower.
 */
fun quarterNow(
    forecast: List<DayForecast>,
    nowEpochSeconds: Long,
): QuarterHour? = quartersAhead(forecast.firstOrNull()?.quarterHours.orEmpty(), nowEpochSeconds)?.first()

/** Whether rain or snow is falling now by the 15-minute forecast ([quarterNow]), or null without one. */
fun rainingNow(
    forecast: List<DayForecast>,
    nowEpochSeconds: Long,
): Boolean? = quarterNow(forecast, nowEpochSeconds)?.wet

/** Up to 2.5 mm an hour is light rain, up to 7.6 moderate, as in the WMO codes' words. */
private const val LIGHT_MM_PER_QUARTER = 2.5 / 4
private const val MODERATE_MM_PER_QUARTER = 7.6 / 4

/**
 * The reading as the screen and the notifications show it: when the 15-minute forecast has rain or
 * snow falling now and the reading doesn't, its condition, words and icon say so ("Rain", "light
 * rain", the rain icon by day or night), so nothing beside a "Rain for the next 2 hours" line says
 * it's dry. The reading's own rain, drizzle, snow or storm stands.
 */
fun CurrentWeather.withRainNow(
    forecast: List<DayForecast>,
    nowEpochSeconds: Long,
): CurrentWeather {
    if (isPrecipitating(conditionMain)) return this
    val quarter = quarterNow(forecast, nowEpochSeconds)?.takeIf { it.wet } ?: return this
    val snow = quarter.snowfallCm > 0
    val amount = when {
        quarter.precipitationMm <= LIGHT_MM_PER_QUARTER -> "light"
        quarter.precipitationMm <= MODERATE_MM_PER_QUARTER -> "moderate"
        else -> "heavy"
    }
    return copy(
        conditionMain = if (snow) "Snow" else "Rain",
        description = "$amount ${if (snow) "snow" else "rain"}",
        iconCode = (if (snow) "13" else "10") + if (iconCode.endsWith("n")) "n" else "d",
    )
}
