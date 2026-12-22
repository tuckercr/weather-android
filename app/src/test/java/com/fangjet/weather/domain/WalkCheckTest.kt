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
    ) = walkAdviceFor(feelsLikeC, slots, utcOffsetSeconds = 0, nowEpochSeconds = start, conditionNow = conditionNow)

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
        utcOffsetSeconds = 0,
        nowEpochSeconds = start,
        conditionNow = conditionNow,
        hasDog = hasDog,
    )!!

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
            utcOffsetSeconds = 0,
            nowEpochSeconds = start,
        )!!
        assertEquals(WalkText(R.string.walk_danger_get_inside), walkCaption(hotNow))
    }

    @Test
    fun `the card warns about hurricane force wind ahead`() {
        val content = walkCardContent(aheadAdvice(slot("6 PM", wind = 35.0), hasDog = false))
        assertEquals(WalkText(R.string.walk_danger_hurricane_from, listOf("6 PM")), content.headline)
        assertEquals(WalkText(R.string.walk_danger_get_inside), content.caption)
        assertTrue(content.isDanger)
        assertTrue(walkCardShown(aheadAdvice(slot("6 PM", wind = 35.0), hasDog = false), hasDog = false, walkCardEnabled = false))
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
            utcOffsetSeconds = 0,
            nowEpochSeconds = start,
        )!!
        assertEquals(WalkText(R.string.walk_caption_and_more, listOf(WalkText(R.string.walk_too_hot), stormsFrom)), walkCaption(hot))
        assertFalse(walkCardShown(hot, hasDog = true, walkCardEnabled = false))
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
        val advice = walkAdviceFor(18.0, listOf(slot(pavement = 60.0)), utcOffsetSeconds = 0, nowEpochSeconds = start, hasDog = false)
        assertNull(advice?.now?.pavement)
        assertEquals(WalkRating.GREAT, advice?.rating)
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
