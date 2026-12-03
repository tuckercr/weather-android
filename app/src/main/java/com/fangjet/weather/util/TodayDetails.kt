package com.fangjet.weather.util

import com.fangjet.weather.domain.HourlySlot
import com.fangjet.weather.domain.PetWeatherThresholds
import com.fangjet.weather.domain.WeatherUnits
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt

// The rules behind the Today tiles, kept free of Compose so they can be tested. Same rules as
// iOS's Utilities/TodayDetails.swift.

/** How far you can see, in the bands Misty's View names. */
enum class VisibilityBand { EXCELLENT, GOOD, MODERATE, POOR }

/** OpenWeather reports visibility up to 10 km and no further, so 10 km means "at least 10 km". */
fun visibilityBand(meters: Int): VisibilityBand =
    when {
        meters >= 10_000 -> VisibilityBand.EXCELLENT
        meters >= 5_000 -> VisibilityBand.GOOD
        meters >= 1_000 -> VisibilityBand.MODERATE
        else -> VisibilityBand.POOR
    }

enum class DistanceUnit { KILOMETERS, MILES, METERS }

data class Distance(
    val value: Double,
    val unit: DistanceUnit,
    val decimals: Int,
)

private const val METERS_PER_MILE = 1609.344

/**
 * Visibility as a number to show beside its band, or null at OpenWeather's 10 km cap, where
 * "Excellent visibility" says it all (and 10 km would read as an odd 6.2 mi). Whole kilometres
 * or miles, except under 1 km: tenths of a mile, or metres to the nearest 100.
 */
fun visibilityDistance(
    meters: Int,
    inMiles: Boolean,
): Distance? {
    if (visibilityBand(meters) == VisibilityBand.EXCELLENT) return null
    val miles = meters / METERS_PER_MILE
    return when {
        inMiles && meters < 1_000 -> Distance((miles * 10).roundToInt().coerceAtLeast(1) / 10.0, DistanceUnit.MILES, 1)
        inMiles -> Distance(miles.roundToInt().coerceAtLeast(1).toDouble(), DistanceUnit.MILES, 0)
        meters < 1_000 -> Distance(((meters / 100.0).roundToInt().coerceAtLeast(1) * 100).toDouble(), DistanceUnit.METERS, 0)
        else -> Distance((meters / 1_000.0).roundToInt().toDouble(), DistanceUnit.KILOMETERS, 0)
    }
}

/** Misty's View's word for the sky. */
enum class SkyCondition { CLEAR, PARTLY_CLOUDY, MOSTLY_CLOUDY, OVERCAST, MIST, HAZE, FOG, SMOKE, DUST }

/**
 * Mist, haze, fog, smoke and dust come from OpenWeather's condition group, since they are what
 * limits the view; otherwise the cloud cover decides. Without a cloud cover (the forecast standing
 * in for an old reading has none), the icon's cloud level decides instead.
 */
fun skyCondition(
    conditionMain: String,
    cloudPercent: Int?,
    iconCode: String,
): SkyCondition {
    when (conditionMain.lowercase()) {
        "mist" -> return SkyCondition.MIST
        "haze" -> return SkyCondition.HAZE
        "fog" -> return SkyCondition.FOG
        "smoke", "ash" -> return SkyCondition.SMOKE
        "dust", "sand" -> return SkyCondition.DUST
    }
    if (cloudPercent == null) {
        return when (iconCode.take(2)) {
            "01" -> SkyCondition.CLEAR
            "02" -> SkyCondition.PARTLY_CLOUDY
            "03" -> SkyCondition.MOSTLY_CLOUDY
            else -> SkyCondition.OVERCAST
        }
    }
    return when {
        cloudPercent <= 10 -> SkyCondition.CLEAR
        cloudPercent <= 50 -> SkyCondition.PARTLY_CLOUDY
        cloudPercent <= 84 -> SkyCondition.MOSTLY_CLOUDY
        else -> SkyCondition.OVERCAST
    }
}

/** Misty's line on the Misty's View tile: one per visibility band by day, and the night ones. */
enum class MistyLine {
    WHOLE_STREET,
    DOWN_THE_BLOCK,
    END_OF_STREET_FUZZY,
    PAST_THE_GARDEN,
    STREETLIGHTS_FUZZY,
    STARS,
    FEW_STARS,
    NO_STARS,
}

/** Misty's daytime line: how far down the street she can see. */
val VisibilityBand.mistyLine: MistyLine
    get() = when (this) {
        VisibilityBand.EXCELLENT -> MistyLine.WHOLE_STREET
        VisibilityBand.GOOD -> MistyLine.DOWN_THE_BLOCK
        VisibilityBand.MODERATE -> MistyLine.END_OF_STREET_FUZZY
        VisibilityBand.POOR -> MistyLine.PAST_THE_GARDEN
    }

/**
 * Misty's line after dark, when how far down the street she can see means little: poor visibility
 * keeps its line, moderate visibility or a murky sky (mist, haze, fog, smoke, dust) blurs the
 * streetlights, and otherwise the cloud says how many stars she can see. Same rule as iOS's
 * `TodayDetails.mistyNightLine(band:sky:)`.
 */
fun mistyNightLine(
    band: VisibilityBand,
    sky: SkyCondition,
): MistyLine =
    when {
        band == VisibilityBand.POOR -> MistyLine.PAST_THE_GARDEN
        band == VisibilityBand.MODERATE || sky in MURKY_SKIES -> MistyLine.STREETLIGHTS_FUZZY
        sky == SkyCondition.CLEAR -> MistyLine.STARS
        sky == SkyCondition.PARTLY_CLOUDY -> MistyLine.FEW_STARS
        else -> MistyLine.NO_STARS
    }

private val MURKY_SKIES = setOf(SkyCondition.MIST, SkyCondition.HAZE, SkyCondition.FOG, SkyCondition.SMOKE, SkyCondition.DUST)

/**
 * Misty's line for the tile, or null without a visibility to go on ([band]). After dark ([dark])
 * it's [mistyNightLine], otherwise the band's daytime line.
 */
fun mistyLine(
    band: VisibilityBand?,
    sky: SkyCondition,
    dark: Boolean,
): MistyLine? =
    when {
        band == null -> null
        dark -> mistyNightLine(band, sky)
        else -> band.mistyLine
    }

/**
 * What the pavement means for paws, from the Remote Config thresholds the walk advice uses.
 * [PAVEMENT_OK] is pavement that's fine while the air itself is too hot or too cold for the pets,
 * so the tile doesn't call it "Safe for paws" beside a walk card saying the opposite. It's still
 * green: the walk card's caption ("Too cold for a long walk.") puts the problem in the air.
 */
enum class PavementBand { DANGEROUS, TOO_HOT, WARM, SAFE, PAVEMENT_OK, FREEZING, ICY }

/**
 * Which of the Paw check tile's five paws this is, 0 (icy) to 4 (dangerous). Icy and below freezing
 * share the first, safe and fine underfoot the second.
 */
val PavementBand.pawScaleStep: Int
    get() = when (this) {
        PavementBand.FREEZING, PavementBand.ICY -> 0
        PavementBand.SAFE, PavementBand.PAVEMENT_OK -> 1
        PavementBand.WARM -> 2
        PavementBand.TOO_HOT -> 3
        PavementBand.DANGEROUS -> 4
    }

/**
 * Below freezing it's only [PavementBand.ICY] after rain or snow ([groundWet]); dry, it's just cold.
 * [feelsLikeC] is the air's feels-like temperature, compared with the pets' hot and cold limits.
 */
fun pavementBand(
    pavementC: Double,
    groundWet: Boolean,
    feelsLikeC: Double,
    thresholds: PetWeatherThresholds,
): PavementBand =
    when {
        pavementC >= thresholds.dangerousPavementC -> PavementBand.DANGEROUS
        pavementC >= thresholds.hotPavementC -> PavementBand.TOO_HOT
        pavementC >= thresholds.warmPavementC -> PavementBand.WARM
        pavementC < thresholds.icyPavementC -> if (groundWet) PavementBand.ICY else PavementBand.FREEZING
        feelsLikeC >= thresholds.petHotC || feelsLikeC <= thresholds.petColdC -> PavementBand.PAVEMENT_OK
        else -> PavementBand.SAFE
    }

/**
 * The Feels Like tile's band, from the Remote Config limits behind the pets' moods and the walk
 * advice: Hot and Cold where the pets are hot and cold, Mild across the walk comfort range, and
 * Chilly and Warm between.
 */
enum class FeelsLikeBand { COLD, CHILLY, MILD, WARM, HOT }

fun feelsLikeBand(
    feelsLikeC: Double,
    thresholds: PetWeatherThresholds,
): FeelsLikeBand =
    when {
        feelsLikeC >= thresholds.petHotC -> FeelsLikeBand.HOT
        feelsLikeC <= thresholds.petColdC -> FeelsLikeBand.COLD
        feelsLikeC < thresholds.comfortMinC -> FeelsLikeBand.CHILLY
        feelsLikeC <= thresholds.comfortMaxC -> FeelsLikeBand.MILD
        else -> FeelsLikeBand.WARM
    }

/** How far the Cold and Hot bands reach past the pets' limits on the Feels Like bar. */
const val FEELS_LIKE_END_BAND_C = 10.0

/**
 * Where the Feels Like bar's mark sits, 0 to 1: five bands of equal width, with the reading placed
 * within its own. The end bands reach [FEELS_LIKE_END_BAND_C] past the pets' limits (-10 and 40 C
 * with the standard thresholds), and the mark stays at the end beyond them.
 */
fun feelsLikeBarPosition(
    feelsLikeC: Double,
    thresholds: PetWeatherThresholds,
): Double {
    val band = feelsLikeBand(feelsLikeC, thresholds)
    // Remote Config validates each limit, but the comfort range may still reach past the pets'
    // limits, so its edges are kept between them.
    val cold = thresholds.petColdC
    val hot = maxOf(thresholds.petHotC, cold)
    val comfortLow = thresholds.comfortMinC.coerceIn(cold, hot)
    val comfortHigh = thresholds.comfortMaxC.coerceIn(comfortLow, hot)
    val (low, high) = when (band) {
        FeelsLikeBand.COLD -> cold - FEELS_LIKE_END_BAND_C to cold
        FeelsLikeBand.CHILLY -> cold to comfortLow
        FeelsLikeBand.MILD -> comfortLow to comfortHigh
        FeelsLikeBand.WARM -> comfortHigh to hot
        FeelsLikeBand.HOT -> hot to hot + FEELS_LIKE_END_BAND_C
    }
    val within = if (high > low) ((feelsLikeC - low) / (high - low)).coerceIn(0.0, 1.0) else 0.5
    return (band.ordinal + within) / FeelsLikeBand.entries.size
}

/**
 * How far the feels-like temperature is from the actual one, in whole degrees, from the two as
 * shown, so the Feels Like tile agrees with the hero: positive when it feels warmer. 0 when they're
 * a degree or less apart, which the tile calls the same.
 */
fun feelsLikeGap(
    feelsLike: Double,
    temperature: Double,
): Int {
    val gap = feelsLike.roundToInt() - temperature.roundToInt()
    return if (abs(gap) <= 1) 0 else gap
}

private val NUMBER_BEFORE_UNIT = Regex("""(\d)[ \u202F](?=°|%|mph\b|m/s|km\b|mi\b|m\b|AM\b|PM\b)""")

/**
 * Joins each number to its unit with a no-break space, so large text never leaves "°F", "mph" or
 * "PM" stranded on a line of its own. A time formatter's narrow no-break space before AM/PM is
 * replaced too, as on iOS, where SwiftUI still wraps at it.
 */
fun keepUnitsTogether(text: String): String = text.replace(NUMBER_BEFORE_UNIT, "$1\u00A0")

/**
 * The Fluff Factor tile's bands. Misty's fur goes from sleek to full floof, with static sparks in
 * dry air. Same bands as iOS's `TodayDetails.FluffLevel`.
 */
enum class FluffLevel { DRY, COMFY, STICKY, MUGGY, SOUPY }

/** Below this humidity the air is dry enough for static. */
private const val DRY_BELOW_PERCENT = 35

/**
 * Mugginess goes by the dew point (humidity alone rises and falls with the temperature): sticky
 * from 16 °C (61 °F), muggy from 18 °C (64 °F), soupy from 21 °C (70 °F). Below that, the air is
 * dry under 35% humidity, when fur crackles with static, and comfy otherwise (cool, damp air
 * included). No dew point means 0% humidity.
 */
fun fluffLevel(
    dewPointC: Double?,
    humidityPercent: Int,
): FluffLevel =
    when {
        dewPointC == null -> FluffLevel.DRY
        dewPointC >= 21.0 -> FluffLevel.SOUPY
        dewPointC >= 18.0 -> FluffLevel.MUGGY
        dewPointC >= 16.0 -> FluffLevel.STICKY
        humidityPercent < DRY_BELOW_PERCENT -> FluffLevel.DRY
        else -> FluffLevel.COMFY
    }

/** Dew point in Celsius (Magnus formula); null when the humidity is 0, where it's undefined. */
fun dewPointC(
    temperatureC: Double,
    humidityPercent: Int,
): Double? {
    if (humidityPercent <= 0) return null
    val a = 17.62
    val b = 243.12
    val gamma = ln(humidityPercent.coerceAtMost(100) / 100.0) + a * temperatureC / (b + temperatureC)
    return b * gamma / (a - gamma)
}

/** The Beaufort scale's names, which the Wind tile shows under the speed. */
enum class WindForce {
    CALM,
    LIGHT_AIR,
    LIGHT_BREEZE,
    GENTLE_BREEZE,
    MODERATE_BREEZE,
    FRESH_BREEZE,
    STRONG_BREEZE,
    NEAR_GALE,
    GALE,
    STRONG_GALE,
    STORM,
    VIOLENT_STORM,
    HURRICANE,
}

internal const val METERS_PER_SECOND_PER_MPH = 0.44704

// The WMO upper bounds of each force, in m/s.
private val BEAUFORT_UPPER_BOUNDS = listOf(0.3, 1.6, 3.4, 5.5, 8.0, 10.8, 13.9, 17.2, 20.8, 24.5, 28.5, 32.7)

fun windForce(
    speed: Double,
    units: WeatherUnits,
): WindForce {
    val metersPerSecond = if (units == WeatherUnits.IMPERIAL) speed * METERS_PER_SECOND_PER_MPH else speed
    val index = BEAUFORT_UPPER_BOUNDS.indexOfFirst { metersPerSecond < it }.let { if (it == -1) BEAUFORT_UPPER_BOUNDS.size else it }
    return WindForce.entries[index]
}

/** The windsock's droop below the horizontal when it's calm. */
const val WINDSOCK_LIMP_DEGREES = 75.0

/** The wind at which the windsock flies straight out: a strong breeze (Beaufort 6), 24 mph. */
private const val WINDSOCK_STRAIGHT_METERS_PER_SECOND = 10.8

/** Gusts are mentioned when they're at least this much stronger than the wind (5 mph). */
private const val GUST_GAP_METERS_PER_SECOND = 2.2

/**
 * The windsock's droop below the horizontal: limp when calm, lifting steadily until it flies
 * straight out from a strong breeze. Same as iOS's `TodayDetails.windsockDroopDegrees`.
 */
fun windsockDroopDegrees(
    speed: Double,
    units: WeatherUnits,
): Double {
    val metersPerSecond = if (units == WeatherUnits.IMPERIAL) speed * METERS_PER_SECOND_PER_MPH else speed
    return WINDSOCK_LIMP_DEGREES * (1 - (metersPerSecond / WINDSOCK_STRAIGHT_METERS_PER_SECOND).coerceIn(0.0, 1.0))
}

/**
 * The gusts the Wind tile mentions ("From the SW, gusts 24"): null unless they stand out from the
 * wind. Same rule as iOS's `TodayDetails.windNote`.
 */
fun gustWorthMentioning(
    speed: Double,
    gust: Double?,
    units: WeatherUnits,
): Double? {
    val toMetersPerSecond = if (units == WeatherUnits.IMPERIAL) METERS_PER_SECOND_PER_MPH else 1.0
    return gust?.takeIf { (it - speed) * toMetersPerSecond >= GUST_GAP_METERS_PER_SECOND }
}

/** Where the day is between sunrise and sunset, for the Daylight tile's arc. */
sealed interface Daylight {
    data class BeforeSunrise(
        val secondsUntil: Long,
    ) : Daylight

    data class Daytime(
        val secondsLeft: Long,
        /** 0 at sunrise, 1 at sunset. */
        val fraction: Float,
    ) : Daylight

    data object AfterSunset : Daylight
}

fun daylight(
    nowEpochSeconds: Long,
    sunriseEpochSeconds: Long,
    sunsetEpochSeconds: Long,
): Daylight =
    when {
        nowEpochSeconds < sunriseEpochSeconds -> Daylight.BeforeSunrise(sunriseEpochSeconds - nowEpochSeconds)
        nowEpochSeconds >= sunsetEpochSeconds || sunsetEpochSeconds <= sunriseEpochSeconds -> Daylight.AfterSunset
        else -> Daylight.Daytime(
            secondsLeft = sunsetEpochSeconds - nowEpochSeconds,
            fraction = (nowEpochSeconds - sunriseEpochSeconds).toFloat() / (sunsetEpochSeconds - sunriseEpochSeconds),
        )
    }

/** What the UV tile says under the index. */
sealed interface UvLine {
    /** Today's peak is still ahead: "Peak 8 at 1 PM". */
    data class Peak(
        val uv: Int,
        val timeLabel: String,
    ) : UvLine

    /** From a high peak (6 and up) on, with a dog: "Shade for pale noses", in the pets' colour. */
    data object PaleNoses : UvLine

    data object AtPeak : UvLine

    data object EasingOff : UvLine

    /** The highest UV left today rounds to 0: "No more UV today". */
    data object NoMore : UvLine
}

/** The UV tile's line from today's highest-UV hour; null without one. Same rules as iOS. */
fun uvLine(
    peak: HourlySlot?,
    nowEpochSeconds: Long,
    hasDog: Boolean,
): UvLine? {
    val uv = peak?.uvIndex?.roundToInt() ?: return null
    if (uv == 0) return UvLine.NoMore
    val start = peak.epochSeconds ?: return UvLine.Peak(uv, peak.timeLabel)
    return when {
        start > nowEpochSeconds -> UvLine.Peak(uv, peak.timeLabel)
        hasDog && uv >= 6 -> UvLine.PaleNoses
        start + 3600 > nowEpochSeconds -> UvLine.AtPeak
        else -> UvLine.EasingOff
    }
}
