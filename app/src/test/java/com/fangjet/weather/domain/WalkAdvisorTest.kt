package com.fangjet.weather.domain

import com.fangjet.weather.R
import com.fangjet.weather.model.WalkText
import com.fangjet.weather.model.hourRange
import com.fangjet.weather.model.walkCaption
import com.fangjet.weather.model.walkCardContent
import com.fangjet.weather.model.walkDetail
import com.fangjet.weather.util.PavementBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WalkAdvisorTest {

    @Test
    fun `pavement that is getting hot makes now only okay, pointing at a cooler hour`() {
        // 43C is between the 40C warm and 46C hot limits.
        val advice = walkAdviceFor(
            24.0,
            listOf(slot("2 PM", 24.0, 0, pavement = 43.0), slot("6 PM", 22.0, 0, pavement = 35.0)),
            utcOffsetSeconds = 0,
            nowEpochSeconds = noonUtc,
        )
        assertEquals(WalkAdvice(WalkRating.OKAY, "6 PM", 43.0), advice.withoutCheck())
        assertEquals(WalkReason.Pavement(PavementBand.WARM), advice?.now?.reason)
    }

    // --- Remote Config thresholds ---

    private val default = PetWeatherThresholds.DEFAULT

    // --- tomorrow ---

    // 2026-01-01T12:00:00Z
    private val noonUtc = 1_767_268_800L
    private val hourSec = 3_600L

    /** Rainy now, so the advice points at the first dry slot ([best], at [bestEpoch]). */
    private fun adviceWithBestAt(
        bestEpoch: Long?,
        utcOffsetSeconds: Int,
        best: String = "7 AM",
    ) = walkAdviceFor(
        15.0,
        listOf(
            slot("3 PM", 15.0, 90, epoch = noonUtc),
            slot(best, 15.0, 0, epoch = bestEpoch),
        ),
        utcOffsetSeconds = utcOffsetSeconds,
        nowEpochSeconds = noonUtc,
    )

    // --- after a walk now ---

    /** 3 PM; the slots below are an hour apart from it. */
    private val t0 = 1_800_000_000L

    private fun outlook(
        slots: List<HourlySlot>,
        feelsLikeC: Double = 20.0,
        sunsetIn: Long? = null,
    ): WalkOutlook? =
        walkAdviceFor(
            feelsLikeC,
            slots,
            utcOffsetSeconds = 0,
            nowEpochSeconds = t0,
            sunsetEpochSeconds = sunsetIn?.let {
                t0 +
                    it
            },
        )?.outlook

    // --- walk windows ---

    /** Now at 11 AM UTC, then [later] as (label, rain chance) an hour apart from noon. */
    private fun windows(
        later: List<Pair<String, Int>>,
        conditionNow: String? = null,
    ) = walkAdviceFor(
        15.0,
        listOf(slot("11 AM", 15.0, 0, epoch = noonUtc - 3600)) +
            later.mapIndexed { i, (label, rain) -> slot(label, 15.0, rain, epoch = noonUtc + i * 3600L) },
        utcOffsetSeconds = 0,
        nowEpochSeconds = noonUtc - 3600,
        conditionNow = conditionNow,
    )?.let(::walkCardContent)

    private fun and(
        first: WalkText,
        then: WalkText,
    ) = WalkText(R.string.walk_caption_and_more, listOf(first, then))

    @Test
    fun `a later best time gives its spell and the next one as a second option`() {
        val card = windows(listOf("12 PM" to 0, "1 PM" to 0, "2 PM" to 80, "3 PM" to 0, "4 PM" to 0, "5 PM" to 80), conditionNow = "Rain")!!
        assertEquals(R.string.walk_title_two, card.title)
        assertEquals(WalkText(R.string.walk_range, listOf("12", "2 PM")), card.headline)
        assertEquals(
            and(
                WalkText(R.string.walk_or, listOf(WalkText(R.string.walk_range, listOf("3", "5 PM")))),
                WalkText(R.string.walk_clears_rain),
            ),
            card.caption,
        )
    }

    @Test
    fun `the card leaves out a second option tomorrow`() {
        val advice = walkAdviceFor(
            15.0,
            listOf(
                slot("11 AM", 15.0, 0, epoch = noonUtc - 3600),
                slot("12 PM", 15.0, 80, epoch = noonUtc),
                slot("1 PM", 15.0, 0, epoch = noonUtc + 3600),
                slot("2 PM", 15.0, 80, epoch = noonUtc + 2 * 3600),
                slot("7 AM", 15.0, 0, epoch = noonUtc + 19 * 3600),
                slot("8 AM", 15.0, 80, epoch = noonUtc + 20 * 3600),
            ),
            utcOffsetSeconds = 0,
            nowEpochSeconds = noonUtc - 3600,
            conditionNow = "Rain",
        )!!
        val card = walkCardContent(advice)
        assertEquals(R.string.walk_title, card.title)
        assertEquals(WalkText(R.string.walk_range, listOf("1", "2 PM")), card.headline)
        assertEquals(WalkText(R.string.walk_clears_rain), card.caption)
    }

    /** Now at 11 AM UTC, rain, then nothing good until 7 AM tomorrow. */
    private fun nothingLeftToday(darkNow: Boolean) =
        walkAdviceFor(
            15.0,
            listOf(
                slot("11 AM", 15.0, 80, epoch = noonUtc - 3600),
                slot("12 PM", 15.0, 80, epoch = noonUtc),
                slot("7 AM", 15.0, 0, epoch = noonUtc + 19 * 3600),
                slot("8 AM", 15.0, 80, epoch = noonUtc + 20 * 3600),
            ),
            utcOffsetSeconds = 0,
            nowEpochSeconds = noonUtc - 3600,
            conditionNow = "Rain",
            darkNow = darkNow,
        )!!.let(::walkCardContent)

    @Test
    fun `by day with nothing left today the card doesn't look to tomorrow`() {
        val card = nothingLeftToday(darkNow = false)
        // 11 AM: the morning's headline, and still why.
        assertEquals(WalkText(R.string.walk_none), card.headline)
        assertEquals(WalkText(R.string.walk_wait_rain), card.caption)
    }

    @Test
    fun `with no time to give the headline suits the time of day`() {
        fun headline(
            isNight: Boolean,
            isMorning: Boolean,
        ) = walkDetail(WalkAdvice(WalkRating.POOR, null, isNight = isNight, isMorning = isMorning))
        assertEquals(WalkText(R.string.walk_none), headline(isNight = false, isMorning = true))
        assertEquals(WalkText(R.string.walk_none_left_today), headline(isNight = false, isMorning = false))
        assertEquals(WalkText(R.string.walk_none_tomorrow_either), headline(isNight = true, isMorning = false))
        // Before dawn, the day ahead is today.
        assertEquals(WalkText(R.string.walk_none), headline(isNight = true, isMorning = true))
    }

    @Test
    fun `with no time to give a wait says why by day only`() {
        val chilly = WalkCheck(listOf(WalkFactor(WalkReason.Cold, WalkLevel.WAIT)))
        assertEquals(WalkText(R.string.walk_wait_cold), walkCaption(WalkAdvice(WalkRating.POOR, null, now = chilly)))
        val showers = WalkCheck(listOf(WalkFactor(WalkReason.Rain(likely = false), WalkLevel.WAIT)))
        assertEquals(WalkText(R.string.walk_wait_maybe_rain), walkCaption(WalkAdvice(WalkRating.POOR, null, now = showers)))
        // At night now's reason isn't why tomorrow is no good.
        assertEquals(null, walkCaption(WalkAdvice(WalkRating.POOR, null, now = chilly, isNight = true)))
    }

    @Test
    fun `at night with nothing left today the card gives tomorrow`() {
        val card = nothingLeftToday(darkNow = true)
        assertEquals(WalkText(R.string.walk_window_tomorrow, listOf(WalkText(R.string.walk_range, listOf("7", "8 AM")))), card.headline)
    }

    @Test
    fun `a walk now ends with today's outlook, not tomorrow`() {
        val card = walkAdviceFor(
            15.0,
            listOf(
                slot("11 AM", 15.0, 0, epoch = noonUtc - 3600),
                slot("12 PM", 15.0, 0, epoch = noonUtc),
                slot("1 PM", 15.0, 80, epoch = noonUtc + 3600),
                slot("2 PM", 15.0, 80, epoch = noonUtc + 2 * 3600),
                slot("7 AM", 15.0, 0, epoch = noonUtc + 19 * 3600),
                slot("8 AM", 15.0, 80, epoch = noonUtc + 20 * 3600),
            ),
            utcOffsetSeconds = 0,
            nowEpochSeconds = noonUtc - 3600,
        )!!.let(::walkCardContent)
        assertEquals(WalkText(R.string.walk_now), card.headline)
        assertEquals(R.string.walk_title, card.title)
    }

    @Test
    fun `a best time without an end is still around that hour`() {
        val card = windows(listOf("12 PM" to 0), conditionNow = "Rain")!!
        assertEquals(R.string.walk_title, card.title)
        assertEquals(WalkText(R.string.walk_around, listOf("12 PM")), card.headline)
        assertEquals(WalkText(R.string.walk_clears_rain), card.caption)
    }

    @Test
    fun `a walk now gives the next spell after the outlook`() {
        val card = windows(listOf("12 PM" to 0, "1 PM" to 80, "2 PM" to 0, "3 PM" to 80))!!
        assertEquals(WalkText(R.string.walk_now), card.headline)
        assertEquals(R.string.walk_title_two, card.title)
        assertEquals(
            and(
                WalkText(R.string.walk_until_rain, listOf("1 PM")),
                WalkText(R.string.walk_again, listOf(WalkText(R.string.walk_range, listOf("2", "3 PM")))),
            ),
            card.caption,
        )
        // A spell that lasts past the outlook's reach isn't news, so no second option either.
        val long = windows((12..19).map { "${if (it > 12) it - 12 else it} ${if (it >= 12) "PM" else "AM"}" to 0 } + ("8 PM" to 80))!!
        assertEquals(R.string.walk_title, long.title)
        assertNull(long.caption)
    }

    @Test
    fun `the range drops the half of the day it shares with its end`() {
        assertEquals(WalkText(R.string.walk_range, listOf("5", "8 PM")), hourRange("5 PM", "8 PM"))
        assertEquals(WalkText(R.string.walk_range, listOf("11 AM", "1 PM")), hourRange("11 AM", "1 PM"))
        assertEquals(WalkText(R.string.walk_range, listOf("17:00", "20:00")), hourRange("17:00", "20:00"))
    }

    private fun slot(
        label: String,
        temp: Double,
        rainChance: Int,
        units: WeatherUnits = WeatherUnits.METRIC,
        pavement: Double? = null,
        hour: Int? = hourOf(label),
        epoch: Long? = null,
        icon: String = "01d",
        airBand: Int? = null,
        wind: Double = 1.0,
    ) = HourlySlot(
        timeLabel = label,
        iconCode = icon,
        description = "clear",
        temperature = temp,
        feelsLike = temp,
        windSpeed = wind,
        windDeg = 0,
        humidity = 50,
        pressure = 1013,
        units = units,
        precipitationChance = rainChance,
        pavementTemperature = pavement,
        localHour = hour,
        epochSeconds = epoch,
        // The lowest US index in the band.
        airQuality = airBand?.let {
            AirQuality(
                AirQuality.Scale.US.bandEdges[it]
                    .toInt() + if (it ==
                    0
                ) {
                    0
                } else {
                    1
                },
                AirQuality.Scale.US,
                null,
            )
        },
    )

    /** Test-only: reads the hour from a "3 PM"-style label. */
    private fun hourOf(label: String): Int? {
        val m = Regex("""^(\d{1,2})\s*([AP])M""").find(label) ?: return null
        val h = m.groupValues[1].toInt() % 12
        return if (m.groupValues[2] == "P") h + 12 else h
    }
}

/**
 * The advice without the verdict behind it, to compare with an expected rating and time. Without
 * isMorning too: the expected values leave it out, and some of these tests are set at 11 AM UTC.
 * The headline tests check it.
 */
private fun WalkAdvice?.withoutCheck(): WalkAdvice? = this?.copy(now = WalkCheck.CLEAR, isMorning = false)
