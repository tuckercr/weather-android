package com.fangjet.weather.domain

import com.fangjet.weather.R
import com.fangjet.weather.model.HeroCaption
import com.fangjet.weather.model.WALK_SUGGESTIONS
import com.fangjet.weather.model.WalkText
import com.fangjet.weather.model.airQualityDogLine
import com.fangjet.weather.model.captionOptions
import com.fangjet.weather.model.heroCaption
import com.fangjet.weather.model.heroWalkCaptions
import com.fangjet.weather.model.rulesOutWalkNow
import com.fangjet.weather.model.walkCaption
import com.fangjet.weather.model.walkCardContent
import com.fangjet.weather.model.walkDetail
import com.fangjet.weather.util.PavementBand
import com.fangjet.weather.util.WindForce
import com.fangjet.weather.util.airNameRes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Same cases as iOS's WalkCheckTests. */
class WalkCheckTest {
    private val default = PetWeatherThresholds.DEFAULT

    private fun check(
        slot: HourlySlot,
        feelsLikeC: Double? = null,
        conditionNow: String? = null,
        darkNow: Boolean = false,
        thresholds: PetWeatherThresholds = default,
        windForceNow: WindForce? = null,
        gustForceNow: WindForce? = null,
        hasDog: Boolean = true,
    ) = walkCheckFor(
        slot,
        thresholds,
        feelsLikeC = feelsLikeC,
        conditionNow = conditionNow,
        windForceNow = windForceNow,
        gustForceNow = gustForceNow,
        darkNow = darkNow,
        hasDog = hasDog,
    )

    // --- the verdict ---

    @Test
    fun `a mild clear hour is great with nothing in the way`() {
        val result = check(slot())
        assertEquals(WalkLevel.GREAT, result.level)
        assertNull(result.reason)
        assertTrue(result.isWalkable)
    }

    @Test
    fun `wind climbs the scale from a near gale to hurricane force`() {
        // Metres per second in the middle of Beaufort 7, 8, 10 and 12.
        assertEquals(WalkLevel.WAIT, check(slot(wind = 15.0)).level)
        assertEquals(WalkLevel.POTTY_ONLY, check(slot(wind = 19.0)).level)
        assertEquals(WalkLevel.STAY_IN, check(slot(wind = 26.0)).level)
        assertEquals(WalkLevel.DANGER, check(slot(wind = 35.0)).level)
        assertEquals(WalkReason.Wind(WindForce.HURRICANE), check(slot(wind = 35.0)).reason)
        assertEquals(WalkLevel.GREAT, check(slot(wind = 8.0)).level)
    }

    @Test
    fun `air follows the remote config band and names the pollutant`() {
        assertEquals(WalkLevel.GREAT, check(slot(airBand = 1)).level)
        assertEquals(WalkLevel.FINE, check(slot(airBand = 2)).level)
        assertTrue(check(slot(airBand = 2)).isWalkable)
        val smoky = check(slot(airBand = 3, pollutant = AirQuality.Pollutant.FINE_PARTICLES))
        assertEquals(WalkLevel.POTTY_ONLY, smoky.level)
        assertEquals(WalkReason.Air(3, AirQuality.Pollutant.FINE_PARTICLES), smoky.reason)
        assertEquals(WalkLevel.STAY_IN, check(slot(airBand = 5)).level)

        val laxer = default.copy(badAirBand = 4)
        assertEquals(WalkLevel.FINE, check(slot(airBand = 3), thresholds = laxer).level)
        assertEquals(WalkLevel.POTTY_ONLY, check(slot(airBand = 4), thresholds = laxer).level)
    }

    @Test
    fun `pavement goes from a wait to keeping pets inside`() {
        assertEquals(WalkLevel.WAIT, check(slot(pavement = 43.0)).level)
        assertEquals(WalkLevel.POTTY_ONLY, check(slot(pavement = 54.0)).level)
        assertEquals(WalkLevel.STAY_IN, check(slot(pavement = 60.0)).level)
        assertEquals(WalkReason.Pavement(PavementBand.DANGEROUS), check(slot(pavement = 60.0)).reason)
        assertEquals(WalkLevel.GREAT, check(slot(pavement = 35.0)).level)
    }

    @Test
    fun `heat and cold are a wait outside the comfort range and potty breaks past the pet limits`() {
        assertEquals(WalkLevel.WAIT, check(slot(), feelsLikeC = 28.0).level)
        assertEquals(WalkLevel.POTTY_ONLY, check(slot(), feelsLikeC = 31.0).level)
        assertEquals(WalkLevel.WAIT, check(slot(), feelsLikeC = 2.0).level)
        assertEquals(WalkLevel.POTTY_ONLY, check(slot(), feelsLikeC = -2.0).level)
        assertEquals(WalkReason.Cold, check(slot(), feelsLikeC = -2.0).reason)
    }

    @Test
    fun `thunderstorms now keep pets inside and rain is a wait`() {
        assertEquals(WalkLevel.STAY_IN, check(slot(), conditionNow = "Thunderstorm").level)
        assertEquals(WalkReason.Storms(likely = true), check(slot(), conditionNow = "Thunderstorm").reason)
        assertEquals(WalkLevel.WAIT, check(slot(), conditionNow = "Drizzle").level)
        assertEquals(WalkLevel.STAY_IN, check(slot(rain = 70, icon = "11d")).level)
        assertEquals(WalkLevel.WAIT, check(slot(rain = 40, icon = "11d")).level)
    }

    @Test
    fun `likely rain goes by the chance as shown`() {
        // 55% shows as 60%: rain. 54% shows as 50%: maybe rain.
        assertEquals(WalkReason.Rain(likely = true), check(slot(rain = 55, icon = "10d")).reason)
        assertEquals(WalkReason.Rain(likely = false), check(slot(rain = 54, icon = "10d")).reason)
        assertEquals(WalkReason.Storms(likely = true), check(slot(rain = 55, icon = "11d")).reason)
        assertEquals(WalkLevel.STAY_IN, check(slot(rain = 55, icon = "11d")).level)
        assertEquals(WalkReason.Storms(likely = false), check(slot(rain = 54, icon = "11d")).reason)
    }

    @Test
    fun `the walk limit goes by the chance as shown`() {
        val limit30 = default.copy(maxRainChancePercent = 30)
        // 25% shows as 30% and meets the limit; 24% shows as 20% and doesn't.
        assertEquals(WalkReason.Rain(likely = false), check(slot(rain = 25, icon = "10d"), thresholds = limit30).reason)
        assertNull(check(slot(rain = 24, icon = "10d"), thresholds = limit30).reason)
        // 5% shows as nothing: no rain, even with the limit at 5.
        assertNull(check(slot(rain = 5, icon = "10d"), thresholds = default.copy(maxRainChancePercent = 5)).reason)
    }

    @Test
    fun `the shown chance is nothing under 10 and otherwise the nearest 10`() {
        assertEquals(0, slot(rain = 5).shownRainChance)
        assertEquals(0, slot(rain = 9).shownRainChance)
        assertEquals(10, slot(rain = 10).shownRainChance)
        assertEquals(30, slot(rain = 25).shownRainChance)
        assertEquals(20, slot(rain = 24).shownRainChance)
        assertEquals(60, slot(rain = 55).shownRainChance)
        assertEquals(50, slot(rain = 54).shownRainChance)
    }

    @Test
    fun `dark is a wait`() {
        assertEquals(WalkReason.Dark, check(slot(icon = "01n")).reason)
        assertEquals(WalkLevel.WAIT, check(slot(), darkNow = true).level)
    }

    @Test
    fun `rain comes before warm pavement at the same level`() {
        // Nairobi on 11-07: drizzle, and pavement getting hot in the sun between showers.
        assertEquals(WalkReason.Rain(likely = true), check(slot(pavement = 43.0), conditionNow = "Drizzle").reason)
    }

    @Test
    fun `the worst factor leads, and heat comes before air before cold`() {
        val result = check(slot(airBand = 3, wind = 15.0), feelsLikeC = 31.0)
        assertEquals(WalkReason.Heat, result.reason)
        assertEquals(WalkLevel.POTTY_ONLY, result.air?.level)
        assertEquals(listOf(WalkLevel.POTTY_ONLY, WalkLevel.POTTY_ONLY, WalkLevel.WAIT), result.factors.map { it.level })
        assertEquals(WalkReason.Wind(WindForce.STORM), check(slot(airBand = 3, wind = 26.0)).reason)
    }

    @Test
    fun `air names`() {
        assertEquals(R.string.walk_air_smoky, airNameRes(AirQuality.Pollutant.FINE_PARTICLES))
        assertEquals(R.string.walk_air_dusty, airNameRes(AirQuality.Pollutant.COARSE_PARTICLES))
        assertEquals(R.string.walk_air_ozone, airNameRes(AirQuality.Pollutant.OZONE))
        assertNull(airNameRes(AirQuality.Pollutant.NITROGEN_DIOXIDE))
        assertNull(airNameRes(null))
    }

    // --- the walk card ---

    private fun advice(
        slots: List<HourlySlot>,
        feelsLikeC: Double = 18.0,
        conditionNow: String? = null,
    ) = walkAdviceFor(feelsLikeC, slots, conditionNow = conditionNow)

    private fun caption(
        slots: List<HourlySlot>,
        conditionNow: String? = null,
    ) = advice(slots, conditionNow = conditionNow)?.let(::walkCaption)

    @Test
    fun `the rating says why when it is more than a wait`() {
        assertEquals(WalkRating.WINDY, advice(listOf(slot(wind = 19.0), slot("4 PM")))?.rating)
        assertEquals(WalkRating.DANGER, advice(listOf(slot(wind = 35.0), slot("4 PM")))?.rating)
        assertEquals(WalkRating.STORMY, advice(listOf(slot(), slot("4 PM")), conditionNow = "Thunderstorm")?.rating)
        assertEquals(WalkRating.OKAY, advice(listOf(slot(wind = 15.0), slot("4 PM")))?.rating)
        assertEquals(WalkText(R.string.walk_danger_hurricane), walkDetail(advice(listOf(slot(wind = 35.0)))!!))
    }

    @Test
    fun `the card caption names the pollutant`() {
        fun air(res: Int) = listOf(WalkText(res))
        assertEquals(
            WalkText(R.string.walk_air_potty, air(R.string.walk_air_smoky)),
            caption(listOf(slot(airBand = 3, pollutant = AirQuality.Pollutant.FINE_PARTICLES), slot("4 PM"))),
        )
        assertEquals(
            WalkText(R.string.walk_air_potty, air(R.string.walk_air_ozone)),
            caption(listOf(slot(airBand = 3, pollutant = AirQuality.Pollutant.OZONE), slot("4 PM"))),
        )
        assertEquals(
            WalkText(R.string.walk_air_potty, air(R.string.walk_air_bad)),
            caption(listOf(slot(airBand = 4, pollutant = AirQuality.Pollutant.NITROGEN_DIOXIDE), slot("4 PM"))),
        )
        assertEquals(
            WalkText(R.string.walk_air_stay_in, air(R.string.walk_air_dusty)),
            caption(listOf(slot(airBand = 5, pollutant = AirQuality.Pollutant.COARSE_PARTICLES), slot("4 PM"))),
        )
    }

    @Test
    fun `the card caption for wind and storms`() {
        assertEquals(WalkText(R.string.walk_gale), caption(listOf(slot(wind = 19.0), slot("4 PM"))))
        assertEquals(WalkText(R.string.walk_storm_wind), caption(listOf(slot(wind = 26.0), slot("4 PM"))))
        assertEquals(WalkText(R.string.walk_danger_stay_inside), caption(listOf(slot(wind = 35.0), slot("4 PM"))))
        // A near gale is only a wait: what's better by the best time.
        assertEquals(WalkText(R.string.walk_clears_wind), caption(listOf(slot(wind = 15.0), slot("4 PM"))))
        assertEquals(WalkText(R.string.walk_storms), caption(listOf(slot(), slot("4 PM")), conditionNow = "Thunderstorm"))
    }

    @Test
    fun `the pavement note says it is about now and never stands in for rain`() {
        val slots = listOf(slot(pavement = 43.0), slot("6 PM", pavement = 30.0))
        assertEquals(WalkText(R.string.walk_pavement_warm, listOf(43)), caption(slots))
        assertEquals(WalkText(R.string.walk_clears_rain), caption(slots, conditionNow = "Drizzle"))
    }

    // --- the hero's caption ---

    @Test
    fun `bad air gives the hero a reason caption naming the pollutant`() {
        val smoky = check(slot(airBand = 3, pollutant = AirQuality.Pollutant.FINE_PARTICLES))
        assertEquals(
            listOf(WalkText(R.string.hero_air_1, listOf(WalkText(R.string.walk_air_smoky))), WalkText(R.string.hero_air_2)),
            heroWalkCaptions(smoky, hasDog = true),
        )
        assertEquals(
            WalkText(R.string.hero_air_no_dog_1, listOf(WalkText(R.string.walk_air_poor))),
            heroWalkCaptions(check(slot(airBand = 3)), hasDog = false)?.first(),
        )
    }

    @Test
    fun `wind and pavement get reason captions but a wait does not`() {
        assertEquals(listOf(WalkText(R.string.hero_hurricane)), heroWalkCaptions(check(slot(wind = 35.0)), hasDog = false))
        assertNotNull(heroWalkCaptions(check(slot(wind = 19.0)), hasDog = true))
        assertNotNull(heroWalkCaptions(check(slot(pavement = 54.0)), hasDog = true))
        assertNull(heroWalkCaptions(check(slot(pavement = 54.0), hasDog = false), hasDog = false))
        assertNull(heroWalkCaptions(check(slot(wind = 15.0)), hasDog = true))
        assertNull(heroWalkCaptions(check(slot(airBand = 2)), hasDog = true))
        // Heat is the scene's to show: the hot mood's captions already say so.
        assertNull(heroWalkCaptions(check(slot(), feelsLikeC = 31.0), hasDog = true))
    }

    @Test
    fun `walk captions are left out at a wait or worse, the dark only by day`() {
        assertTrue(rulesOutWalkNow(check(slot(), feelsLikeC = 2.0), night = false))
        assertTrue(rulesOutWalkNow(check(slot(icon = "10n"), conditionNow = "Rain"), night = true))
        // The night's own captions are about the dark.
        assertFalse(rulesOutWalkNow(check(slot(icon = "01n")), night = true))
        assertFalse(rulesOutWalkNow(check(slot(airBand = 2)), night = false))
        assertEquals(10, WALK_SUGGESTIONS.size)
    }

    @Test
    fun `by day, outside the walking hours rules out the walk captions`() {
        // 3 PM in daylight, but the walking hours end at 2 PM: the card says no more walkies today.
        val late = check(slot(), thresholds = default.copy(walkHoursEnd = 14))
        assertTrue(rulesOutWalkNow(late, night = false))
        assertTrue(heroWeather(late).leaveOutWalkSuggestions)
        assertFalse(heroWeather(check(slot())).leaveOutWalkSuggestions)
    }

    @Test
    fun `at night the hero keeps the evening stroll, by day the same dark hour rules out walks`() {
        val dark = check(slot(icon = "01n"))

        fun weather(mood: PetMood) =
            heroCaption(dark, null, mood, 1_704_067_200L + 21 * 3600, 0, hasDog = true, partlyCloudy = false) as HeroCaption.Weather
        assertFalse(weather(PetMood.NIGHT).leaveOutWalkSuggestions)
        assertTrue(weather(PetMood.FAIR).leaveOutWalkSuggestions)
    }

    @Test
    fun `a hurricane later rules out the walk captions, storms later don't`() {
        val now = check(slot())
        assertTrue(heroWeather(now, WalkWarning.Hurricane("5 PM")).leaveOutWalkSuggestions)
        // The card says "Now is a great time. Storms from 5 PM.": a walk now still fits.
        assertFalse(heroWeather(now, WalkWarning.Storms("5 PM")).leaveOutWalkSuggestions)
    }

    @Test
    fun `the air quality tile follows the walk rules`() {
        assertEquals(3, airQualityDogLine(3, default))
        assertEquals(2, airQualityDogLine(3, default.copy(badAirBand = 4)))
        assertEquals(5, airQualityDogLine(5, default))
        assertEquals(0, airQualityDogLine(0, default))
        assertEquals(1, airQualityDogLine(1, default))
    }

    // --- fixes from the 11-07 review ---

    @Test
    fun `now's wind comes from the current reading, not the forecast hour`() {
        // The Wind tile shows the reading: a hurricane under a calmer hour, and calm under a gale.
        assertEquals(WalkLevel.DANGER, check(slot(wind = 26.0), windForceNow = WindForce.HURRICANE).level)
        assertEquals(WalkLevel.GREAT, check(slot(wind = 19.0), windForceNow = WindForce.GENTLE_BREEZE).level)
        assertEquals(
            WalkRating.DANGER,
            walkAdviceFor(18.0, listOf(slot(wind = 26.0)), windForceNow = WindForce.HURRICANE)?.rating,
        )
    }

    @Test
    fun `hurricane force gusts are a danger`() {
        assertEquals(WalkLevel.DANGER, check(slot(wind = 19.0), gustForceNow = WindForce.HURRICANE).level)
        assertEquals(WalkReason.Wind(WindForce.HURRICANE), check(slot(wind = 19.0), gustForceNow = WindForce.HURRICANE).reason)
        // Lesser gusts are left to the Wind tile.
        assertEquals(WalkLevel.POTTY_ONLY, check(slot(wind = 19.0), gustForceNow = WindForce.STORM).level)
    }

    // --- warnings about later ---

    private val start = 1_762_516_800L

    private fun aheadAdvice(
        later: HourlySlot,
        hours: Int = 3,
        now: HourlySlot = slot(),
        conditionNow: String? = null,
        hasDog: Boolean = true,
    ) = walkAdviceFor(
        18.0,
        listOf(now.copy(epochSeconds = start), later.copy(epochSeconds = start + hours * 3600L)),
        nowEpochSeconds = start,
        conditionNow = conditionNow,
        hasDog = hasDog,
    )!!

    @Test
    fun `hurricane force wind in the next few hours is a warning, not the verdict on now`() {
        val advice = aheadAdvice(slot("4 PM", wind = 35.0))
        assertEquals(WalkWarning.Hurricane("4 PM"), advice.warning)
        // Great now stays great: the hour under way has a breeze.
        assertEquals(WalkRating.GREAT, advice.rating)
        assertTrue(advice.now.factors.none { it.level == WalkLevel.DANGER })
        assertTrue(advice.isDanger)
        // Later today, beyond 6 hours, still counts, as the morning briefing warned of it (now is
        // noon UTC, so 9 PM).
        assertEquals(WalkWarning.Hurricane("9 PM"), aheadAdvice(slot("9 PM", wind = 35.0), hours = 9).warning)
        // Tomorrow, beyond 6 hours, isn't news yet; within 6 hours it is, even after midnight.
        assertNull(aheadAdvice(slot("2 AM", wind = 35.0), hours = 14).warning)
        // Storms keep the 6 hours: later today isn't news yet.
        assertNull(aheadAdvice(slot("9 PM", rain = 80, icon = "11d"), hours = 9).warning)
        assertEquals(WalkWarning.Storms("6 PM"), aheadAdvice(slot("6 PM", rain = 80, icon = "11d"), hours = 6).warning)
        val late = start + 10 * 3600L
        val overnight =
            walkAdviceFor(18.0, listOf(slot(epoch = late), slot("1 AM", wind = 35.0, epoch = late + 3 * 3600L)), nowEpochSeconds = late)
        assertEquals(WalkWarning.Hurricane("1 AM"), overnight?.warning)
        // An hour without a time never counts.
        val untimed = walkAdviceFor(18.0, listOf(slot(epoch = start), slot("4 PM", wind = 35.0)), nowEpochSeconds = start)
        assertNull(untimed?.warning)
    }

    @Test
    fun `hurricane force wind now gives no warning`() {
        val advice = aheadAdvice(slot("4 PM", wind = 35.0), now = slot(wind = 35.0))
        assertEquals(WalkRating.DANGER, advice.rating)
        assertNull(advice.warning)
        assertTrue(advice.isDanger)
        // Nor storms ahead: hurricane force now is warning enough.
        assertNull(aheadAdvice(slot("4 PM", rain = 80, icon = "11d"), now = slot(wind = 35.0)).warning)
        // The hurricane-ahead caption replaces the reason about now.
        val hotNow = walkAdviceFor(
            35.0,
            listOf(slot(epoch = start), slot("6 PM", wind = 35.0, epoch = start + 3 * 3600L)),
            nowEpochSeconds = start,
        )!!
        assertEquals(WalkText(R.string.walk_danger_get_inside), walkCaption(hotNow))
    }

    @Test
    fun `likely storms ahead are a warning, unless storms are already here`() {
        val storms = slot("4 PM", rain = 80, icon = "11d")
        assertEquals(WalkWarning.Storms("4 PM"), aheadAdvice(storms).warning)
        assertFalse(aheadAdvice(storms).isDanger)
        assertNull(aheadAdvice(storms, conditionNow = "Thunderstorm").warning)
        // A chance of storms under 60% is only maybe.
        assertNull(aheadAdvice(slot("4 PM", rain = 40, icon = "11d")).warning)
        // Hurricane force wind wins over storms.
        assertEquals(WalkWarning.Hurricane("4 PM"), aheadAdvice(storms.copy(windSpeed = 35.0)).warning)
    }

    @Test
    fun `the slot rules for warnings`() {
        assertTrue(isHurricaneForce(slot(wind = 35.0)))
        assertFalse(isHurricaneForce(slot(wind = 30.0)))
        // The chance as the hourly strip shows it: 55% shows as 60%, 54% as 50%.
        assertTrue(hasLikelyStorms(slot(rain = 55, icon = "11d"), default))
        assertFalse(hasLikelyStorms(slot(rain = 54, icon = "11d"), default))
        assertFalse(hasLikelyStorms(slot(rain = 90, icon = "10d"), default))
    }

    @Test
    fun `the card warns about hurricane force wind ahead`() {
        val content = walkCardContent(aheadAdvice(slot("6 PM", wind = 35.0), hasDog = false))
        assertEquals(WalkText(R.string.walk_danger_hurricane_from, listOf("6 PM")), content.headline)
        assertEquals(WalkText(R.string.walk_danger_get_inside), content.caption)
        assertTrue(content.isDanger)
        assertTrue(walkCardShown(aheadAdvice(slot("6 PM", wind = 35.0), hasDog = false), walkCardEnabled = false))
        // Hurricane force now is as before.
        val now = walkCardContent(aheadAdvice(slot("6 PM"), now = slot(wind = 35.0)))
        assertEquals(WalkText(R.string.walk_danger_hurricane), now.headline)
        assertEquals(WalkText(R.string.walk_danger_stay_inside), now.caption)
        assertTrue(now.isDanger)
    }

    @Test
    fun `the card adds storms ahead to the caption`() {
        val storms = slot("4 PM", rain = 80, icon = "11d")
        val stormsFrom = WalkText(R.string.walk_storms_from, listOf("4 PM"))
        // Great now, with the outlook already saying storms: left as it is.
        val great = walkCardContent(aheadAdvice(storms))
        assertEquals(WalkText(R.string.walk_now), great.headline)
        assertEquals(WalkText(R.string.walk_until_storms, listOf("4 PM")), great.caption)
        assertFalse(great.isDanger)
        // Not a walk now, with no caption of its own: the storms are the caption.
        val dark = aheadAdvice(storms, now = slot(icon = "01n"))
        assertEquals(stormsFrom, walkCaption(dark))
        // A caption of its own: the storms follow it.
        val hot = walkAdviceFor(
            35.0,
            listOf(slot(epoch = start), storms.copy(epochSeconds = start + 3 * 3600L)),
            nowEpochSeconds = start,
        )!!
        assertEquals(WalkText(R.string.walk_caption_and_more, listOf(WalkText(R.string.walk_too_hot), stormsFrom)), walkCaption(hot))
        assertFalse(walkCardShown(hot, walkCardEnabled = false))
    }

    @Test
    fun `drizzle now under an hour of likely thunderstorms is storms`() {
        val result = check(slot(rain = 80, icon = "11d"), conditionNow = "Drizzle")
        assertEquals(WalkReason.Storms(likely = true), result.reason)
        assertEquals(WalkLevel.STAY_IN, result.level)
        // A wetter forecast that's no worse leaves what's happening now.
        assertEquals(WalkReason.Rain(likely = true), check(slot(rain = 80, icon = "10d"), conditionNow = "Drizzle").reason)
    }

    @Test
    fun `without a dog the pavement is not weighed`() {
        // Dangerously hot pavement under smoky air: it leads with a dog, and isn't there without one.
        val hot = slot(pavement = 60.0, airBand = 3, pollutant = AirQuality.Pollutant.FINE_PARTICLES)
        assertEquals(WalkReason.Pavement(PavementBand.DANGEROUS), check(hot).reason)
        assertNull(check(hot, hasDog = false).pavement)
        assertEquals(WalkReason.Air(3, AirQuality.Pollutant.FINE_PARTICLES), check(hot, hasDog = false).reason)
        assertEquals(
            WalkText(R.string.hero_air_no_dog_1, listOf(WalkText(R.string.walk_air_smoky))),
            heroWalkCaptions(check(hot, hasDog = false), hasDog = false)?.first(),
        )
        assertEquals(WalkText(R.string.hero_pavement_1), heroWalkCaptions(check(hot), hasDog = true)?.first())
        // The advice for now leaves it out too.
        val advice = walkAdviceFor(18.0, listOf(slot(pavement = 60.0)), hasDog = false)
        assertNull(advice?.now?.pavement)
        assertEquals(WalkRating.GREAT, advice?.rating)
    }

    @Test
    fun `air quality switched off leaves the air out`() {
        val off = default.copy(airQualityEnabled = false)
        val smoky = slot(airBand = 4, pollutant = AirQuality.Pollutant.FINE_PARTICLES)
        assertNull(check(smoky, thresholds = off).air)
        assertEquals(WalkLevel.GREAT, check(smoky, thresholds = off).level)
        assertFalse(smoky.hasBadAirForWalking(off))
        assertTrue(smoky.hasBadAirForWalking(default))
    }

    @Test
    fun `isWalkable agrees with the check`() {
        listOf(slot(), slot(airBand = 2), slot(pavement = 49.0), slot(wind = 15.0), slot(rain = 40), slot(icon = "01n")).forEach {
            assertEquals(check(it).isWalkable, isWalkableHour(it, default))
        }
    }

    @Test
    fun `advice for a reading takes now from the reading`() {
        // A hurricane in the reading, under a calm forecast hour: the reading is what's happening.
        val reading = CurrentWeather(
            cityName = "Austin",
            conditionMain = "Clear",
            description = "Clear sky",
            iconCode = "01d",
            temperature = 18.0,
            feelsLike = 18.0,
            tempMin = 10.0,
            tempMax = 20.0,
            humidityPercent = 50,
            pressureHpa = 1013,
            windSpeed = 35.0,
            windDeg = 90,
            visibilityMeters = 10_000,
            cloudPercent = 0,
            units = WeatherUnits.METRIC,
        )
        val start = 1_762_516_800L
        val day = DayForecast(
            dateLabel = "Fri, Nov 7",
            conditionMain = "Clear",
            description = "clear",
            iconCode = "01d",
            temperature = 18.0,
            feelsLike = 18.0,
            tempMin = 10.0,
            tempMax = 20.0,
            units = WeatherUnits.METRIC,
            hourlySlots = listOf(slot(epoch = start), slot("4 PM", epoch = start + 3600)),
        )
        assertEquals(WalkRating.DANGER, walkAdviceForReading(reading, listOf(day), default, start)?.rating)
        assertNull(walkAdviceForReading(reading, emptyList(), default, start))
    }

    @Test
    fun `the walk card shows with a dog, and a danger warning for everyone`() {
        assertTrue(walkCardShown(WalkAdvice(WalkRating.OKAY, "4 PM"), walkCardEnabled = true))
        assertFalse(walkCardShown(WalkAdvice(WalkRating.OKAY, "4 PM"), walkCardEnabled = false))
        assertTrue(walkCardShown(WalkAdvice(WalkRating.DANGER, null), walkCardEnabled = false))
        assertTrue(walkCardShown(WalkAdvice(WalkRating.GREAT, null, warning = WalkWarning.Hurricane("6 PM")), walkCardEnabled = false))
        assertFalse(walkCardShown(WalkAdvice(WalkRating.GREAT, null, warning = WalkWarning.Storms("6 PM")), walkCardEnabled = false))
    }

    @Test
    fun `the walk's reason comes before a seasonal theme's caption, and the theme before the weather's`() {
        val now = 1_704_067_200L + 15 * 3600

        fun caption(
            walk: WalkCheck?,
            theme: String?,
        ) = heroCaption(walk, theme, PetMood.FAIR, now, 0, hasDog = true, partlyCloudy = false)
        val smoky = check(slot(airBand = 3))

        assertTrue(caption(smoky, "Happy Halloween!") is HeroCaption.Walk)
        assertEquals(HeroCaption.Theme("Happy Halloween!"), caption(check(slot()), "Happy Halloween!"))
        val weather = caption(check(slot()), null) as HeroCaption.Weather
        assertEquals(R.array.pet_caption_fair, weather.captions)
        assertEquals(R.array.pet_caption_fair_no_dog, weather.noDogCaptions)
        assertFalse(weather.leaveOutWalkSuggestions)
        // Rain now rules out a walk, so the captions that suggest one are left out.
        val rainy = caption(check(slot(icon = "10d"), conditionNow = "Rain"), null) as HeroCaption.Weather
        assertTrue(rainy.leaveOutWalkSuggestions)
    }

    @Test
    fun `walk captions give way, and the no-dog ones stand in when none are left`() {
        val evening = listOf("Quiet night. Time for one last stroll?", "One more lap?")
        val noDog = listOf("Evening zoomies, courtesy of Misty.")
        val suggestions = evening.toSet()
        val rainy = check(slot(icon = "10n"), conditionNow = "Rain")
        assertEquals(noDog, captionOptions(evening, noDog, suggestions, rulesOutWalkNow(rainy, night = true)))
        // The dark alone keeps the evening's walk.
        assertEquals(evening, captionOptions(evening, noDog, suggestions, rulesOutWalkNow(check(slot(icon = "01n")), night = true)))
        assertEquals(
            listOf("Nap weather."),
            captionOptions(listOf("One more lap?", "Nap weather."), noDog, suggestions, rulesOutWalkNow(rainy, night = true)),
        )
    }

    // --- helpers ---

    /** The hero's weather caption choice at 3 PM on a fair day. */
    private fun heroWeather(
        walk: WalkCheck,
        warning: WalkWarning? = null,
    ) = heroCaption(walk, null, PetMood.FAIR, 1_704_067_200L + 15 * 3600, 0, hasDog = true, partlyCloudy = false, warning = warning)
        as HeroCaption.Weather

    /** A metric hour at 3 PM, 18C, clear and calm unless told otherwise. */
    private fun slot(
        label: String = "3 PM",
        rain: Int = 0,
        icon: String = "01d",
        pavement: Double? = null,
        airBand: Int? = null,
        pollutant: AirQuality.Pollutant? = null,
        wind: Double = 1.0,
        epoch: Long? = null,
    ) = HourlySlot(
        timeLabel = label,
        iconCode = icon,
        description = "clear",
        temperature = 18.0,
        feelsLike = 18.0,
        windSpeed = wind,
        windDeg = 0,
        humidity = 50,
        pressure = 1013,
        units = WeatherUnits.METRIC,
        precipitationChance = rain,
        pavementTemperature = pavement,
        localHour = if (label == "3 PM") 15 else 16,
        epochSeconds = epoch,
        // The lowest US index in the band.
        airQuality = airBand?.let {
            AirQuality(
                AirQuality.Scale.US.bandEdges[it]
                    .toInt() + if (it == 0) 0 else 1,
                AirQuality.Scale.US,
                pollutant,
            )
        },
    )
}
