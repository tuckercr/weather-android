package com.fangjet.weather.worker

import androidx.work.ListenableWorker.Result
import com.fangjet.weather.StringsXml
import com.fangjet.weather.data.CachedLocationWeather
import com.fangjet.weather.data.testLocationWeatherRepository
import com.fangjet.weather.data.weatherRequest
import com.fangjet.weather.domain.AirQuality
import com.fangjet.weather.domain.CurrentWeather
import com.fangjet.weather.domain.DayForecast
import com.fangjet.weather.domain.HourlySlot
import com.fangjet.weather.domain.PetMood
import com.fangjet.weather.domain.PetWeatherThresholds
import com.fangjet.weather.domain.QuarterHour
import com.fangjet.weather.domain.SavedLocation
import com.fangjet.weather.domain.WalkAdvice
import com.fangjet.weather.domain.WalkChange
import com.fangjet.weather.domain.WalkCheck
import com.fangjet.weather.domain.WalkFactor
import com.fangjet.weather.domain.WalkLevel
import com.fangjet.weather.domain.WalkOutlook
import com.fangjet.weather.domain.WalkRating
import com.fangjet.weather.domain.WalkReason
import com.fangjet.weather.domain.WalkWarning
import com.fangjet.weather.domain.WalkWindow
import com.fangjet.weather.domain.WeatherUnits
import com.fangjet.weather.domain.walkAdviceForReading
import com.fangjet.weather.domain.withHurricaneNow
import com.fangjet.weather.util.NextRain
import com.fangjet.weather.util.WindForce
import com.fangjet.weather.util.description
import com.fangjet.weather.util.text
import com.fangjet.weather.util.windForce
import com.fangjet.weather.util.withRainNow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class NotificationWorkerLogicTest {

    // --- result routing ---

    @Test
    fun `returns success immediately when no locations are saved`() =
        runTest {
            val posted = mutableListOf<Pair<String, String>>()
            val logic = logic(savedLocations = emptyList(), postNotification = { posted += it.title to it.body })

            val result = logic.doWork()

            assertEquals(Result.success(), result)
            assertEquals(emptyList<Pair<String, String>>(), posted)
        }

    @Test
    fun `returns retry when weather fetch fails`() =
        runTest {
            val logic = logic(
                fetchCurrentWeather = { _, _ -> kotlin.Result.failure(RuntimeException("offline")) },
            )

            assertEquals(Result.retry(), logic.doWork())
        }

    @Test
    fun `returns success and posts notification when weather fetch succeeds`() =
        runTest {
            val posted = mutableListOf<Pair<String, String>>()
            val logic = logic(postNotification = { posted += it.title to it.body })

            assertEquals(Result.success(), logic.doWork())
            assertEquals(1, posted.size)
        }

    @Test
    fun `returns success without posting when permission is denied`() =
        runTest {
            val posted = mutableListOf<Pair<String, String>>()
            val logic = logic(
                hasNotificationPermission = { false },
                postNotification = { posted += it.title to it.body },
            )

            assertEquals(Result.success(), logic.doWork())
            assertEquals(emptyList<Pair<String, String>>(), posted)
        }

    // --- daily_weather_notifications_enabled ---

    @Test
    fun `daily weather notifications switched off posts nothing but still fetches and succeeds`() =
        runTest {
            val posted = mutableListOf<Pair<String, String>>()
            var fetches = 0
            val logic = logic(
                fetchCurrentWeather = { _, _ ->
                    fetches++
                    kotlin.Result.success(weather())
                },
                postNotification = { posted += it.title to it.body },
                isDailyWeatherNotificationEnabled = { false },
            )

            assertEquals(Result.success(), logic.doWork())
            assertEquals(emptyList<Pair<String, String>>(), posted)
            assertEquals(1, fetches)
        }

    @Test
    fun `daily weather notifications switched on posts as before`() =
        runTest {
            val posted = mutableListOf<Pair<String, String>>()
            val logic = logic(
                postNotification = { posted += it.title to it.body },
                isDailyWeatherNotificationEnabled = { true },
            )

            assertEquals(Result.success(), logic.doWork())
            assertEquals(1, posted.size)
        }

    @Test
    fun `a failing daily weather notifications switch falls back to posting`() =
        runTest {
            val posted = mutableListOf<Pair<String, String>>()
            val logic = logic(
                postNotification = { posted += it.title to it.body },
                isDailyWeatherNotificationEnabled = { throw IllegalStateException("Remote Config unavailable") },
            )

            assertEquals(Result.success(), logic.doWork())
            assertEquals(1, posted.size)
        }

    // --- fetch routing ---

    @Test
    fun `passes lat-lon and null label to fetch when location has coordinates`() =
        runTest {
            var capturedLat: Double? = "not-called".hashCode().toDouble()
            var capturedLon: Double? = "not-called".hashCode().toDouble()
            val logic = logic(
                savedLocations = listOf(london),
                fetchCurrentWeather = { _, loc ->
                    capturedLat = loc.latitude
                    capturedLon = loc.longitude
                    kotlin.Result.success(weather())
                },
            )

            logic.doWork()

            assertEquals(london.latitude, capturedLat)
            assertEquals(london.longitude, capturedLon)
        }

    @Test
    fun `passes null lat-lon when location has no coordinates`() =
        runTest {
            var capturedLat: Double? = 99.0
            var capturedLon: Double? = 99.0
            val logic = logic(
                savedLocations = listOf(cityByName),
                fetchCurrentWeather = { _, loc ->
                    capturedLat = loc.latitude
                    capturedLon = loc.longitude
                    kotlin.Result.success(weather(cityName = "Austin"))
                },
            )

            logic.doWork()

            assertNull(capturedLat)
            assertNull(capturedLon)
        }

    @Test
    fun `passes location label as query when location has no coordinates`() =
        runTest {
            var capturedLabel: String? = null
            val logic = logic(
                savedLocations = listOf(cityByName),
                fetchCurrentWeather = { _, loc ->
                    capturedLabel = loc.label
                    kotlin.Result.success(weather(cityName = "Austin"))
                },
            )

            logic.doWork()

            assertEquals(cityByName.label, capturedLabel)
        }

    // --- notification content ---

    @Test
    fun `briefing title is the temperature, the sky and the API city name`() =
        runTest {
            var captured: WeatherNotification? = null
            val logic = logic(
                fetchCurrentWeather = { _, _ ->
                    kotlin.Result.success(weather(temperature = 86.4, cityName = "London, GB"))
                },
                postNotification = { captured = it },
            )

            logic.doWork()

            assertEquals("86° and clear in London, GB", captured?.title)
            assertEquals(NotificationKind.MORNING_BRIEFING, captured?.kind)
        }

    @Test
    fun `briefing body uses forecast high-low when forecast is available`() =
        runTest {
            var capturedBody: String? = null
            val logic = logic(
                fetchCurrentWeather = { _, _ ->
                    kotlin.Result.success(weather(tempMin = 50.0, tempMax = 60.0))
                },
                fetchForecast = { _, _ ->
                    kotlin.Result.success(listOf(forecast(tempMin = 45.0, tempMax = 99.0)))
                },
                postNotification = { capturedBody = it.body },
            )

            logic.doWork()

            // Should use forecast values (99/45), not weather values (60/50)
            assertEquals("High 99°, low 45°.", capturedBody)
        }

    @Test
    fun `briefing body ignores a forecast whose first day is tomorrow`() =
        runTest {
            var capturedBody: String? = null
            val logic = logic(
                fetchCurrentWeather = { _, _ ->
                    kotlin.Result.success(weather(tempMin = 50.0, tempMax = 60.0))
                },
                fetchForecast = { _, _ ->
                    kotlin.Result.success(listOf(forecast(tempMin = 45.0, tempMax = 99.0, dateLabel = "Tue, Jan 2")))
                },
                postNotification = { capturedBody = it.body },
            )

            logic.doWork()

            assertEquals("High 60°, low 50°.", capturedBody)
        }

    @Test
    fun `briefing body uses today's entry even when it is not first`() =
        runTest {
            var capturedBody: String? = null
            val logic = logic(
                fetchForecast = { _, _ ->
                    kotlin.Result.success(
                        listOf(
                            forecast(tempMin = 10.0, tempMax = 20.0, dateLabel = "Sun, Dec 31"),
                            forecast(tempMin = 45.0, tempMax = 99.0),
                        ),
                    )
                },
                postNotification = { capturedBody = it.body },
            )

            logic.doWork()

            assertEquals("High 99°, low 45°.", capturedBody)
        }

    @Test
    fun `briefing body falls back to current weather temps when forecast fails`() =
        runTest {
            var capturedBody: String? = null
            val logic = logic(
                fetchCurrentWeather = { _, _ ->
                    kotlin.Result.success(weather(tempMin = 50.0, tempMax = 99.0))
                },
                fetchForecast = { _, _ -> kotlin.Result.failure(RuntimeException("offline")) },
                postNotification = { capturedBody = it.body },
            )

            logic.doWork()

            assertEquals("High 99°, low 50°.", capturedBody)
        }

    @Test
    fun `the morning briefing switch posts nothing`() =
        runTest {
            var posted = false
            logic(postNotification = { posted = true }, isBriefingEnabled = false).doWork()
            assertFalse(posted)
        }

    // --- buildBriefingContent (pure formatter) ---

    @Test
    fun `the day's rain chance is mentioned from 40 percent, rounded`() {
        val (_, wet) = buildBriefingContent(StringsXml, weather(), forecast(tempMin = 48.0, tempMax = 91.0, rainChance = 57), walk = null)
        assertEquals("High 91°, low 48°, 60% chance of rain.", wet)
        val (_, dry) = buildBriefingContent(StringsXml, weather(), forecast(tempMin = 48.0, tempMax = 91.0, rainChance = 34), walk = null)
        assertEquals("High 91°, low 48°.", dry)
    }

    @Test
    fun `rain is named by its description, everything else by the sky`() {
        val (rainy, _) = buildBriefingContent(
            StringsXml,
            weather(temperature = 61.0, cityName = "Tokyo", conditionMain = "Rain", description = "light rain"),
            null,
            walk = null,
        )
        assertEquals("61° and light rain in Tokyo", rainy)
        val (cloudy, _) = buildBriefingContent(
            StringsXml,
            weather(temperature = 85.6, cityName = "Tokyo", conditionMain = "Clouds", cloudPercent = 40),
            null,
            walk = null,
        )
        assertEquals("86° and partly cloudy in Tokyo", cloudy)
    }

    @Test
    fun `with a dog the briefing says when to walk`() {
        fun body(walk: WalkAdvice) = buildBriefingContent(StringsXml, weather(tempMin = 50.0, tempMax = 70.0), null, walk).second

        assertEquals("High 70°, low 50°. Sunny says now's a great time for a walk.", body(WalkAdvice(WalkRating.GREAT, null)))
        assertEquals("High 70°, low 50°. Sunny's picked 1 PM for a walk.", body(WalkAdvice(WalkRating.OKAY, "1 PM")))
        assertEquals(
            "High 70°, low 50°. Not a good day for walkies.",
            body(WalkAdvice(WalkRating.OKAY, "7 AM", bestTimeIsTomorrow = true)),
        )
        assertEquals("High 70°, low 50°. Not a good day for walkies.", body(WalkAdvice(WalkRating.POOR, null)))
    }

    @Test
    fun `with a dog the briefing says when bad air shortens the walk`() {
        fun body(
            walk: WalkAdvice,
            badAir: String,
        ) = buildBriefingContent(StringsXml, weather(tempMin = 50.0, tempMax = 70.0), null, walk, badAir).second

        assertEquals(
            "High 70°, low 50°. Sunny says now's a great time for a walk. Smoky air today, so keep it short.",
            body(WalkAdvice(WalkRating.GREAT, null), "Smoky air today"),
        )
        assertEquals(
            "High 70°, low 50°. Sunny's picked 1 PM for a walk. High ozone today, so keep it short.",
            body(WalkAdvice(WalkRating.OKAY, "1 PM"), "High ozone today"),
        )
        assertEquals(
            "High 70°, low 50°. Poor air today, so potty breaks only.",
            body(WalkAdvice(WalkRating.BAD_AIR, null), "Poor air today"),
        )
    }

    @Test
    fun `bad air in notifications uses the hero's names for it`() {
        fun phrase(air: AirQuality.Pollutant) =
            badAirPhrase(StringsXml, listOf(forecast(slots = listOf(slot(9, rain = 0, air = air)))), 0, NOW, PetWeatherThresholds.DEFAULT)
        // The names come from strings.xml, through the same mapping as the hero's caption.
        assertEquals("${string("walk_air_smoky")} today", phrase(AirQuality.Pollutant.FINE_PARTICLES))
        assertEquals("${string("walk_air_dusty")} today", phrase(AirQuality.Pollutant.COARSE_PARTICLES))
        assertEquals("${string("walk_air_ozone")} today", phrase(AirQuality.Pollutant.OZONE))
        assertEquals("${string("walk_air_poor")} today", phrase(AirQuality.Pollutant.NITROGEN_DIOXIDE))
    }

    @Test
    fun `bad air is named by the worst walking hour left today`() {
        fun phrase(vararg slots: HourlySlot) =
            badAirPhrase(StringsXml, listOf(forecast(slots = slots.toList())), 0, NOW, PetWeatherThresholds.DEFAULT)

        assertEquals("Smoky air today", phrase(slot(9, rain = 0, air = AirQuality.Pollutant.FINE_PARTICLES)))
        assertEquals("Dusty air today", phrase(slot(9, rain = 0, air = AirQuality.Pollutant.COARSE_PARTICLES)))
        assertEquals(
            "High ozone today",
            phrase(
                slot(9, rain = 0, air = AirQuality.Pollutant.FINE_PARTICLES, index = 155),
                slot(15, rain = 0, air = AirQuality.Pollutant.OZONE, index = 210),
            ),
        )
        assertEquals("Poor air today", phrase(slot(9, rain = 0, air = AirQuality.Pollutant.NITROGEN_DIOXIDE)))
        // Clean air, an hour already over, and a night hour don't count.
        assertNull(phrase(slot(9, rain = 0)))
        assertNull(phrase(slot(7, rain = 0, air = AirQuality.Pollutant.FINE_PARTICLES)))
        assertNull(phrase(slot(23, rain = 0, air = AirQuality.Pollutant.FINE_PARTICLES)))
    }

    // --- hurricane and storm warnings ---

    private fun hurricane(hour: Int) = slot(hour, rain = 0).copy(windSpeed = 80.0)

    private fun storms(hour: Int) = slot(hour, rain = 80).copy(iconCode = "11d")

    private fun day(vararg replaced: HourlySlot) = (8..20).map { h -> replaced.firstOrNull { it.localHour == h } ?: slot(h, rain = 0) }

    private fun warning(
        slots: List<HourlySlot>,
        weather: CurrentWeather = weather(),
    ) = briefingWarning(weather, listOf(forecast(slots = slots)), NOW, PetWeatherThresholds.DEFAULT)

    @Test
    fun `the briefing warns about hurricane force wind now or later today, and storms later`() {
        // Now is the reading's wind or the hour under way's forecast, as on the walk card.
        assertEquals(BriefingWarning.HurricaneNow, warning(day(), weather().copy(windSpeed = 80.0)))
        assertEquals(BriefingWarning.HurricaneNow, warning(day(hurricane(8))))
        assertEquals(BriefingWarning.HurricaneNow, warning(day(hurricane(8), hurricane(9))))
        assertEquals(BriefingWarning.HurricaneFrom("9 AM"), warning(day(hurricane(9))))
        assertEquals(BriefingWarning.HurricaneFrom("2 PM"), warning(day(hurricane(14))))
        assertEquals(BriefingWarning.StormsFrom("4 PM"), warning(day(storms(16))))
        // Hurricane force wins over storms, even earlier ones.
        assertEquals(BriefingWarning.HurricaneFrom("2 PM"), warning(day(storms(10), hurricane(14))))
        // Storms in the hour under way: the title already says so.
        assertNull(warning(day(storms(8))))
        // Tomorrow, an hour already over, a maybe: nothing.
        assertNull(warning(day() + slot(30, rain = 0).copy(windSpeed = 80.0, timeLabel = "6 AM")))
        assertNull(warning(day(hurricane(7))))
        assertNull(warning(day(slot(16, rain = 40).copy(iconCode = "11d"))))
    }

    @Test
    fun `hurricane force wind takes the walk sentence's place, with a dog or without`() {
        fun body(
            warning: BriefingWarning,
            walk: WalkAdvice?,
        ) = buildBriefingContent(StringsXml, weather(tempMin = 50.0, tempMax = 70.0), null, walk, "Smoky air today", warning).second

        val now = "High 70°, low 50°. Hurricane force winds. Stay inside, away from the windows."
        assertEquals(now, body(BriefingWarning.HurricaneNow, WalkAdvice(WalkRating.DANGER, null)))
        assertEquals(now, body(BriefingWarning.HurricaneNow, null))
        val later = "High 70°, low 50°. Hurricane force winds from 2 PM. Get everyone inside before then."
        assertEquals(later, body(BriefingWarning.HurricaneFrom("2 PM"), WalkAdvice(WalkRating.GREAT, null)))
        assertEquals(later, body(BriefingWarning.HurricaneFrom("2 PM"), null))
    }

    @Test
    fun `storms later come before the walk sentence`() {
        fun body(walk: WalkAdvice?) =
            buildBriefingContent(
                StringsXml,
                weather(tempMin = 50.0, tempMax = 70.0),
                null,
                walk,
                warning = BriefingWarning.StormsFrom("4 PM"),
            ).second

        assertEquals("High 70°, low 50°. Storms from 4 PM. Sunny's picked 10 AM for a walk.", body(WalkAdvice(WalkRating.OKAY, "10 AM")))
        assertEquals("High 70°, low 50°. Storms from 4 PM.", body(null))
    }

    @Test
    fun `the morning run words the warnings from the day's hours`() =
        runTest {
            val posted = mutableListOf<WeatherNotification>()

            suspend fun run(
                slots: List<HourlySlot>,
                hasDog: Boolean,
            ) = logic(
                fetchForecast = { _, _ -> kotlin.Result.success(listOf(forecast(slots = slots))) },
                hasDog = hasDog,
                postNotification = { posted += it },
            ).doWork()
            run(day(storms(16)), hasDog = true)
            run(day(storms(16)), hasDog = false)
            run(day(hurricane(14)), hasDog = true)
            run(day(storms(8)), hasDog = true)

            assertEquals("High 85°, low 55°. Storms from 4 PM. Sunny says now's a great time for a walk.", posted[0].body)
            assertEquals("High 85°, low 55°. Storms from 4 PM.", posted[1].body)
            assertEquals("High 85°, low 55°. Hurricane force winds from 2 PM. Get everyone inside before then.", posted[2].body)
            assertFalse(posted[3].body.contains("Storms"))
        }

    // --- walk time planning ---

    @Test
    fun `the morning run plans the walk nudge for the day's best time`() =
        runTest {
            var planned: Long? = null
            logic(
                fetchForecast = { _, _ -> kotlin.Result.success(listOf(forecast(slots = wetMorningDryLater()))) },
                isWalkTimeEnabled = true,
                hasDog = true,
                scheduleWalkTime = { planned = it },
            ).doWork()

            assertEquals(DAY_START + 11 * HOUR, planned)
        }

    @Test
    fun `Remote Config can switch the walk nudge off for everyone`() =
        runTest {
            var planned: Long? = null
            logic(
                fetchForecast = { _, _ -> kotlin.Result.success(listOf(forecast(slots = wetMorningDryLater()))) },
                isWalkTimeEnabled = true,
                isWalkTimeRemotelyEnabled = false,
                hasDog = true,
                scheduleWalkTime = { planned = it },
            ).doWork()
            assertEquals(null, planned)
        }

    @Test
    fun `no walk nudge without a dog, even with its switch on`() =
        runTest {
            var planned: Long? = null
            logic(
                fetchForecast = { _, _ -> kotlin.Result.success(listOf(forecast(slots = wetMorningDryLater()))) },
                isWalkTimeEnabled = true,
                hasDog = false,
                scheduleWalkTime = { planned = it },
            ).doWork()
            assertEquals(null, planned)

            val dry = listOf(forecast(slots = (8..12).map { slot(it, rain = 0) }))
            logic(
                fetchForecast = { _, _ -> kotlin.Result.success(dry) },
                isWalkTimeEnabled = true,
                isBriefingEnabled = false,
                hasDog = false,
                scheduleWalkTime = { planned = it },
            ).doWork()
            assertEquals(null, planned)
        }

    @Test
    fun `no walk nudge when its switch is off`() =
        runTest {
            var planned: Long? = null
            logic(
                fetchForecast = { _, _ -> kotlin.Result.success(listOf(forecast(slots = wetMorningDryLater()))) },
                isWalkTimeEnabled = false,
                scheduleWalkTime = { planned = it },
            ).doWork()

            assertEquals(null, planned)
        }

    @Test
    fun `when now is the time, the briefing says so, or without it the nudge goes now`() =
        runTest {
            val dry = listOf(forecast(slots = (8..12).map { slot(it, rain = 0) }))
            var planned: Long? = null
            logic(fetchForecast = { _, _ ->
                kotlin.Result.success(dry)
            }, isWalkTimeEnabled = true, hasDog = true, scheduleWalkTime = { planned = it })
                .doWork()
            assertEquals(null, planned)

            logic(
                fetchForecast = { _, _ -> kotlin.Result.success(dry) },
                isWalkTimeEnabled = true,
                isBriefingEnabled = false,
                hasDog = true,
                scheduleWalkTime = { planned = it },
            ).doWork()
            assertEquals(NOW, planned)
        }

    @Test
    fun `with the walk card off in Remote Config, the briefing names no walk, and the nudge goes now`() =
        runTest {
            val dry = listOf(forecast(slots = (8..12).map { slot(it, rain = 0) }))
            val posted = mutableListOf<WeatherNotification>()
            var planned: Long? = null
            logic(
                fetchForecast = { _, _ -> kotlin.Result.success(dry) },
                isWalkTimeEnabled = true,
                isWalkCardRemotelyEnabled = false,
                hasDog = true,
                postNotification = { posted += it },
                scheduleWalkTime = { planned = it },
            ).doWork()

            assertFalse(posted.single().body.contains("walk"))
            // The briefing doesn't say it's a great time, so the Walk time switch's nudge does.
            assertEquals(NOW, planned)
        }

    @Test
    fun `the rain alert says walk now only when the walk card's verdict on now is a walk`() {
        fun check(vararg factors: WalkFactor) = WalkCheck(factors.toList())

        assertTrue(walkFitsBeforeRain(null))
        assertTrue(walkFitsBeforeRain(check()))
        assertTrue(walkFitsBeforeRain(check(WalkFactor(WalkReason.Wind(WindForce.FRESH_BREEZE), WalkLevel.FINE))))
        // Rain in the verdict is rain now (the reading's): the coming shower is already left out.
        assertFalse(walkFitsBeforeRain(check(WalkFactor(WalkReason.Rain(likely = true), WalkLevel.WAIT))))
        // Anything else the walk card would wait for.
        assertFalse(walkFitsBeforeRain(check(WalkFactor(WalkReason.Dark, WalkLevel.WAIT))))
        assertFalse(walkFitsBeforeRain(check(WalkFactor(WalkReason.Heat, WalkLevel.POTTY_ONLY))))
        assertFalse(walkFitsBeforeRain(check(WalkFactor(WalkReason.Storms(likely = true), WalkLevel.STAY_IN))))
    }

    @Test
    fun `the walk nudge goes when now is still a great time, and not when it's raining`() =
        runTest {
            val posted = mutableListOf<WeatherNotification>()

            fun walkLogic(slots: List<HourlySlot>) =
                WalkTimeLogic(
                    getSavedLocations = { listOf(london) },
                    refreshWeather = { kotlin.Result.success(weather(cityName = "London")) },
                    refreshForecast = { kotlin.Result.success(listOf(forecast(slots = slots))) },
                    hasNotificationPermission = { true },
                    postNotification = { posted += it },
                    strings = StringsXml,
                    isWalkTimeEnabled = { true },
                    nowEpochSeconds = { NOW },
                )

            walkLogic((8..12).map { slot(it, rain = 90) }).doWork()
            assertTrue(posted.isEmpty())

            walkLogic((8..12).map { slot(it, rain = 0) }).doWork()
            assertEquals(NotificationKind.WALK_TIME, posted.single().kind)
            assertEquals("Time for a walk", posted.single().title)
            assertEquals("72° and clear in London. Sunny's waiting by the door.", posted.single().body)
        }

    @Test
    fun `the walk nudge goes once a day at most, and is recorded when it goes`() =
        runTest {
            val posted = mutableListOf<WeatherNotification>()
            val recorded = mutableListOf<Long>()

            suspend fun run(lastWalkNudgeAt: Long?) =
                WalkTimeLogic(
                    getSavedLocations = { listOf(london) },
                    refreshWeather = { kotlin.Result.success(weather(cityName = "London")) },
                    refreshForecast = { kotlin.Result.success(listOf(forecast(slots = (8..12).map { slot(it, rain = 0) }))) },
                    hasNotificationPermission = { true },
                    postNotification = { posted += it },
                    strings = StringsXml,
                    isWalkTimeEnabled = { true },
                    lastWalkNudgeAt = { lastWalkNudgeAt },
                    setLastWalkNudgeAt = { recorded += it },
                    nowEpochSeconds = { NOW },
                    zone = ZoneOffset.UTC,
                ).doWork()

            // One went earlier today: none again.
            run(lastWalkNudgeAt = DAY_START + 7 * HOUR)
            assertTrue(posted.isEmpty())

            // Yesterday's doesn't count.
            run(lastWalkNudgeAt = DAY_START - 2 * HOUR)
            assertEquals(1, posted.size)
            assertEquals(listOf(NOW), recorded)
        }

    // --- walk time planned the same day ---

    private suspend fun planToday(
        now: Long = DAY_START + 10 * HOUR,
        slots: List<HourlySlot> = wetMorningDryLater(),
        walkTimeOn: Boolean = true,
        hasDog: Boolean = true,
        remotelyOn: Boolean = true,
        permission: Boolean = true,
        lastWalkNudgeAt: Long? = null,
        cached: Boolean = true,
    ): Long? {
        var planned: Long? = null
        WalkTimeTodayLogic(
            getSavedLocations = { listOf(london) },
            cachedWeather = { weather().takeIf { cached } },
            cachedForecast = { listOf(forecast(slots = slots)).takeIf { cached } },
            hasNotificationPermission = { permission },
            isWalkTimeRemotelyEnabled = { remotelyOn },
            isWalkTimeEnabled = { walkTimeOn },
            hasDog = { hasDog },
            lastWalkNudgeAt = { lastWalkNudgeAt },
            scheduleWalkTime = { planned = it },
            nowEpochSeconds = { now },
            zone = ZoneOffset.UTC,
        ).plan()
        return planned
    }

    @Test
    fun `turning Walk time or the dog on during the day plans today's nudge for the best time ahead`() =
        runTest {
            // 10 AM, raining until 11.
            assertEquals(DAY_START + 11 * HOUR, planToday())
            // From 8:30 on: earlier, the 8:30 run plans the day's nudge itself.
            assertEquals(DAY_START + 11 * HOUR, planToday(now = NOW))
            assertNull(planToday(now = DAY_START + 8 * HOUR))
        }

    @Test
    fun `the same-day plan keeps to the morning run's switches`() =
        runTest {
            assertNull(planToday(walkTimeOn = false))
            assertNull(planToday(hasDog = false))
            assertNull(planToday(remotelyOn = false))
            assertNull(planToday(permission = false))
        }

    @Test
    fun `the same-day plan is from the cache, once a day, and only for a time still ahead`() =
        runTest {
            // Nothing cached yet, as on a first launch.
            assertNull(planToday(cached = false))
            // A nudge has gone today; yesterday's doesn't count.
            assertNull(planToday(lastWalkNudgeAt = DAY_START + 9 * HOUR))
            assertEquals(DAY_START + 11 * HOUR, planToday(lastWalkNudgeAt = DAY_START - 2 * HOUR))
            // Now is great: the walk card already says so.
            assertNull(planToday(slots = (8..14).map { slot(it, rain = 0) }))
            // Rain for the rest of the day: the best time is tomorrow.
            assertNull(planToday(slots = (10..23).map { slot(it, rain = 90) } + (24..30).map { slot(it, rain = 0) }))
        }

    // --- walk nudge warnings ---

    @Test
    fun `the walk nudge's warning replaces the bad-air sentence`() {
        fun body(warning: WalkWarning?) = buildWalkTimeContent(StringsXml, weather(cityName = "London"), "Smoky air today", warning).second

        assertEquals("72° and clear in London. Sunny's waiting by the door. Smoky air today, so a short one.", body(null))
        assertEquals(
            "72° and clear in London. Sunny's waiting by the door. Storms from 4 PM, so be back by then.",
            body(WalkWarning.Storms("4 PM")),
        )
        assertEquals(
            "72° and clear in London. Sunny's waiting by the door. Hurricane force winds from 4 PM, so be back by then.",
            body(WalkWarning.Hurricane("4 PM")),
        )
    }

    @Test
    fun `the walk nudge warns as the walk card does`() =
        runTest {
            val posted = mutableListOf<WeatherNotification>()

            suspend fun run(slots: List<HourlySlot>) =
                WalkTimeLogic(
                    getSavedLocations = { listOf(london) },
                    refreshWeather = { kotlin.Result.success(weather(cityName = "London")) },
                    refreshForecast = { kotlin.Result.success(listOf(forecast(slots = slots))) },
                    hasNotificationPermission = { true },
                    postNotification = { posted += it },
                    strings = StringsXml,
                    isWalkTimeEnabled = { true },
                    nowEpochSeconds = { NOW },
                ).doWork()

            // Now is 8:30: storms count within 6 hours (by 2:30 PM), hurricane force wind all day, as on
            // the walk card.
            run(day(hurricane(11)))
            run(day(storms(10)))
            run(day(storms(14)))
            run(day(storms(15)))
            run(day(hurricane(19)))

            val door = "72° and clear in London. Sunny's waiting by the door."
            assertEquals("$door Hurricane force winds from 11 AM, so be back by then.", posted[0].body)
            assertEquals("$door Storms from 10 AM, so be back by then.", posted[1].body)
            assertEquals("$door Storms from 2 PM, so be back by then.", posted[2].body)
            assertEquals(door, posted[3].body)
            // Hurricane force wind this evening: the card shows its Danger warning, and the nudge says so.
            assertEquals("$door Hurricane force winds from 7 PM, so be back by then.", posted[4].body)
        }

    // --- rain alerts ---

    private fun rainFrom(startQuarter: Int) =
        listOf(forecast(quarters = (0 until 12).map { QuarterHour(NOW + it * 900L, if (it >= startQuarter) 0.5 else 0.0) }))

    @Test
    fun `rain the 15-minute forecast has falling now shows on the reading`() {
        val wet = weather().withRainNow(rainFrom(0), NOW) { it.description() }
        assertEquals("Rain", wet.conditionMain)
        assertEquals("light rain", wet.description)
        assertEquals("10d", wet.iconCode)
        val heavySnow = listOf(forecast(quarters = (0 until 12).map { QuarterHour(NOW + it * 900L, 2.5, 3.0) }))
        weather().copy(iconCode = "04n").withRainNow(heavySnow, NOW) { it.description() }.let {
            assertEquals("Snow", it.conditionMain)
            assertEquals("heavy snow", it.description)
            assertEquals("13n", it.iconCode)
        }
        // Only starting at 9:15, or no 15-minute forecast: the reading stands.
        assertEquals(weather(), weather().withRainNow(rainFrom(3), NOW) { it.description() })
        assertEquals(weather(), weather().withRainNow(emptyList(), NOW) { it.description() })
        // The reading's own storm stands too.
        val storm = weather().copy(conditionMain = "Thunderstorm", description = "thunderstorm", iconCode = "11d")
        assertEquals(storm, storm.withRainNow(rainFrom(0), NOW) { it.description() })
    }

    @Test
    fun `the 15-minute forecast decides whether the hour under way rules out a walk for rain`() {
        fun now(
            hourChance: Int,
            quarters: List<QuarterHour>,
            icon: String = "01d",
        ) = walkAdviceForReading(
            weather(),
            listOf(
                forecast(
                    slots = listOf(slot(8, rain = hourChance).copy(iconCode = icon)) + (9..12).map {
                        slot(it, rain = 0)
                    },
                    quarters = quarters,
                ),
            ),
            PetWeatherThresholds.DEFAULT,
            NOW,
        )?.rating

        // Dry now with rain from 9:15: the hour's 40% doesn't stop a walk now, so the card and the
        // rain alert's "Walk now" agree.
        assertEquals(WalkRating.GREAT, now(40, rainFrom(3).single().quarterHours))
        // Wet now: rain, whatever the hour's chance.
        assertNotEquals(WalkRating.GREAT, now(0, rainFrom(0).single().quarterHours))
        // Without a 15-minute forecast the hour's chance stands, and a storm hour keeps its chance.
        assertNotEquals(WalkRating.GREAT, now(40, emptyList()))
        assertNotEquals(WalkRating.GREAT, now(80, rainFrom(3).single().quarterHours, icon = "11d"))
    }

    @Test
    fun `the walk card isn't great while the 15-minute forecast has rain falling`() {
        val dry = (8..12).map { slot(it, rain = 0) }

        fun quarters(wetFrom: Int) = (0 until 12).map { QuarterHour(NOW + it * 900L, if (it >= wetFrom) 0.5 else 0.0) }

        val raining = walkAdviceForReading(
            weather(),
            listOf(forecast(slots = dry, quarters = quarters(0))),
            PetWeatherThresholds.DEFAULT,
            NOW,
        )!!
        assertNotEquals(WalkRating.GREAT, raining.rating)
        assertTrue(raining.now.factors.any { it.reason is WalkReason.Rain })
        // Rain only on its way at 9:15: a walk now still fits.
        val coming = walkAdviceForReading(
            weather(),
            listOf(forecast(slots = dry, quarters = quarters(3))),
            PetWeatherThresholds.DEFAULT,
            NOW,
        )!!
        assertEquals(WalkRating.GREAT, coming.rating)
        // Good until the rain, by the 15-minute forecast, not until the next hour that isn't walkable.
        assertEquals("9:15 AM" to WalkChange.RAIN, coming.outlook.shownUntil())
    }

    @Test
    fun `after rain the 15-minute forecast has starting soon, the walk card says when it's good again`() {
        // Dry hours to 10 AM; 11 AM is too wet to walk.
        val hours = (8..12).map { slot(it, rain = if (it == 11) 80 else 0) }

        fun advice(wet: (Int) -> Boolean) =
            walkAdviceForReading(
                weather(),
                listOf(forecast(slots = hours, quarters = (0 until 12).map { QuarterHour(NOW + it * 900L, if (wet(it)) 0.5 else 0.0) })),
                PetWeatherThresholds.DEFAULT,
                NOW,
            )!!

        // A shower from 9:15 to 9:45: "Good until 9:15 AM, then rain. Good again 9:45 to 11 AM.", not
        // the hour after 11 AM.
        val shower = advice { it in 3..4 }
        assertEquals("9:15 AM" to WalkChange.RAIN, shower.outlook.shownUntil())
        assertEquals(Triple("9:45 AM", "11 AM", false), shower.nextWindow.shown())
        // A longer one to 10:30 leaves only half an hour before the wet 11 AM: too short to offer, so
        // it's the next walkable hour's spell instead.
        assertEquals(Triple("12 PM", null, false), advice { it in 3..7 }.nextWindow.shown())
        // Rain from 9 o'clock reads "9 AM", as the hours do. With no end to it in the 15-minute
        // forecast (to 11 AM), "Good again" is the hourly forecast's next walkable hour after that:
        // not 10 AM, which the 15-minute forecast has wet, and not the wet 11 AM.
        val settled = advice { it >= 2 }
        assertEquals("9 AM" to WalkChange.RAIN, settled.outlook.shownUntil())
        assertEquals(Triple("12 PM", null, false), settled.nextWindow.shown())
        // And none when the hourly forecast has no walkable hour after it either.
        val wetDay = walkAdviceForReading(
            weather(),
            listOf(
                forecast(
                    slots = (8..12).map { slot(it, rain = if (it >= 11) 80 else 0) },
                    quarters = (0 until 12).map { QuarterHour(NOW + it * 900L, if (it >= 2) 0.5 else 0.0) },
                ),
            ),
            PetWeatherThresholds.DEFAULT,
            NOW,
        )!!
        assertNull(wetDay.nextWindow)
    }

    @Test
    fun `the hour under way's hurricane force wind shows on the reading, as the walk card counts it`() {
        val hurricaneHour = listOf(
            forecast(
                slots =
                    listOf(slot(8, rain = 0).copy(windSpeed = 80.0, windDeg = 220)) + (9..12).map { slot(it, rain = 0) },
            ),
        )
        val shown = weather().withHurricaneNow(hurricaneHour, NOW)
        // The Wind tile reads 80 mph from the south-west, not the reading's breeze.
        assertEquals(80.0, shown.windSpeed, 0.0)
        assertEquals(220, shown.windDeg)
        assertEquals(WindForce.HURRICANE, windForce(shown.windSpeed, shown.units))
        // In metric, the forecast's mph become m/s.
        val metric = weather().copy(units = WeatherUnits.METRIC, windSpeed = 5.0).withHurricaneNow(hurricaneHour, NOW)
        assertEquals(80.0 * 0.44704, metric.windSpeed, 0.001)
        // Only the hour under way, and only when the reading has less.
        assertEquals(weather(), weather().withHurricaneNow(listOf(forecast(slots = (8..12).map { slot(it, rain = 0) })), NOW))
        val later = listOf(forecast(slots = listOf(slot(8, rain = 0), slot(9, rain = 0).copy(windSpeed = 80.0))))
        assertEquals(weather(), weather().withHurricaneNow(later, NOW))
        val stormy = weather().copy(windSpeed = 90.0)
        assertEquals(stormy, stormy.withHurricaneNow(hurricaneHour, NOW))
    }

    @Test
    fun `hurricane force wind in the hour under way's forecast is danger now on the walk card`() {
        val advice = walkAdviceForReading(
            weather(),
            listOf(forecast(slots = listOf(slot(8, rain = 0).copy(windSpeed = 80.0)) + (9..12).map { slot(it, rain = 0) })),
            PetWeatherThresholds.DEFAULT,
            NOW,
        )!!
        assertEquals(WalkRating.DANGER, advice.rating)
        // The briefing says the same: "Hurricane force winds. Stay inside, away from the windows."
        assertEquals(
            BriefingWarning.HurricaneNow,
            briefingWarning(
                weather(),
                listOf(forecast(slots = listOf(slot(8, rain = 0).copy(windSpeed = 80.0)))),
                NOW,
                PetWeatherThresholds.DEFAULT,
            ),
        )
    }

    @Test
    fun `the rain alert says walk now only when the walk card would`() =
        runTest {
            val posted = mutableListOf<WeatherNotification>()
            val rainAt915 = listOf(
                forecast(
                    slots = (8..12).map { slot(it, rain = 0) },
                    quarters = (0 until 12).map { QuarterHour(NOW + it * 900L, if (it >= 3) 0.5 else 0.0) },
                ),
            )
            val alerts = RainAlertLogic(
                isEnabled = { true },
                hasDog = { true },
                lastAlertStart = { null },
                setLastAlertStart = {},
                postNotification = { posted += it },
                strings = StringsXml,
                nowEpochSeconds = { NOW },
            )

            alerts.check(london, weather(), rainAt915)
            // Too hot for paws now (feels like 100°F): no "walk now".
            alerts.check(london, weather(temperature = 102.0), rainAt915)
            // The walk card switched off for everyone in Remote Config: no "walk now" either.
            RainAlertLogic(
                isEnabled = { true },
                hasDog = { true },
                lastAlertStart = { null },
                setLastAlertStart = {},
                postNotification = { posted += it },
                strings = StringsXml,
                isWalkCardRemotelyEnabled = { false },
                nowEpochSeconds = { NOW },
            ).check(london, weather(), rainAt915)

            assertEquals("Rain on the way in London. Walk now or wait it out.", posted[0].body)
            assertEquals("Rain on the way in London. Misty's staying in.", posted[1].body)
            assertEquals("Rain on the way in London. Misty's staying in.", posted[2].body)
        }

    @Test
    fun `rain alerts come within the hour before rain starts`() {
        assertEquals(NOW + 3 * 900, rainAlertFor(rainFrom(3), NOW, 0, lastAlertStart = null)?.epochSeconds)
        // 75 minutes away: too early.
        assertEquals(null, rainAlertFor(rainFrom(5), NOW, 0, lastAlertStart = null))
    }

    @Test
    fun `rain alerts stay quiet at night and for rain already alerted about`() {
        // NOW is 8:30 AM UTC; at UTC-10 it's 10:30 PM.
        assertEquals(null, rainAlertFor(rainFrom(2), NOW, -10 * 3600, lastAlertStart = null))
        assertEquals(null, rainAlertFor(rainFrom(2), NOW, 0, lastAlertStart = NOW - HOUR))
        assertEquals(NOW + 2 * 900, rainAlertFor(rainFrom(2), NOW, 0, lastAlertStart = NOW - 5 * HOUR)?.epochSeconds)
    }

    @Test
    fun `the rain alert is posted once per shower, only when it's switched on`() =
        runTest {
            val posted = mutableListOf<WeatherNotification>()
            var lastStart: Long? = null

            fun rainLogic(enabled: Boolean) =
                RainAlertLogic(
                    isEnabled = { enabled },
                    hasDog = { true },
                    lastAlertStart = { lastStart },
                    setLastAlertStart = { lastStart = it },
                    postNotification = { posted += it },
                    strings = StringsXml,
                    nowEpochSeconds = { NOW },
                )

            rainLogic(enabled = false).check(london, weather(), rainFrom(3))
            assertTrue(posted.isEmpty())

            rainLogic(enabled = true).check(london, weather(), rainFrom(3))
            rainLogic(enabled = true).check(london, weather(), rainFrom(3))
            assertEquals(NotificationKind.RAIN, posted.single().kind)
            assertEquals(PetMood.RAIN, posted.single().mood)
            assertEquals(NOW + 3 * 900, lastStart)

            // Nothing to go on without the refreshed weather and forecast.
            lastStart = null
            rainLogic(enabled = true).check(london, null, rainFrom(3))
            assertEquals(1, posted.size)
        }

    @Test
    fun `rain alert text names the time and the city, and mentions the walk only when one fits`() {
        val rain = NextRain.Starting(DAY_START + 15 * HOUR + 900, snow = false)
        val (title, body) = buildRainAlertContent(StringsXml, rain, "Knoxville", 0, walkNow = true)
        assertEquals("Rain starting around 3:15 PM", title.replace('\u202F', ' '))
        // On the hour it reads "3 PM", as the walk card and the hourly strip do.
        val onTheHour =
            buildRainAlertContent(StringsXml, NextRain.Starting(DAY_START + 15 * HOUR, snow = false), "Knoxville", 0, walkNow = true)
        assertEquals("Rain starting around 3 PM", onTheHour.first.replace('\u202F', ' '))
        assertEquals("Rain on the way in Knoxville. Walk now or wait it out.", body)
        assertEquals(
            "Rain on the way in Knoxville. Misty's staying in.",
            buildRainAlertContent(StringsXml, rain, "Knoxville", 0, walkNow = false).second,
        )
        assertTrue(
            buildRainAlertContent(
                StringsXml,
                NextRain.Starting(DAY_START, snow = true),
                "Oslo",
                0,
                walkNow = true,
            ).first.startsWith("Snow starting"),
        )
    }

    @Test
    fun `today is the city's date, not the device's`() =
        runTest {
            val posted = mutableListOf<WeatherNotification>()
            // A forecast day whose hours start at noon UTC on Monday: 2 AM Monday at UTC-10. At 8:30 AM
            // UTC it's still Sunday evening there, so for that city it isn't today yet, and the
            // reading's own high and low stand in.
            val monday = listOf(forecast(tempMin = 55.0, tempMax = 85.0, slots = (12..16).map { slot(it, rain = 0) }))
            logic(fetchForecast = { _, _ -> kotlin.Result.success(monday) }, postNotification = { posted += it }).doWork()
            logic(
                fetchCurrentWeather = { _, _ -> kotlin.Result.success(weather(utcOffsetSeconds = -10 * 3600)) },
                fetchForecast = { _, _ -> kotlin.Result.success(monday) },
                postNotification = { posted += it },
            ).doWork()

            assertTrue(posted[0].body.startsWith("High 85°, low 55°"))
            assertTrue(posted[1].body.startsWith("High 80°, low 60°"))
        }

    @Test
    fun `the briefing's high and low take in the temperature now, as the hero's do`() =
        runTest {
            val posted = mutableListOf<WeatherNotification>()
            logic(
                fetchCurrentWeather = { _, _ -> kotlin.Result.success(weather(temperature = 90.0)) },
                postNotification = { posted += it },
            ).doWork()

            assertTrue(posted.single().body.startsWith("High 90°, low 55°"))
        }

    @Test
    fun `the notification carries the pets' mood and hemisphere for its picture`() =
        runTest {
            val posted = mutableListOf<WeatherNotification>()
            // 72 °F and clear in the daytime: the fair scene (mild, so no sunglasses).
            logic(postNotification = { posted += it }).doWork()
            logic(
                savedLocations = listOf(SavedLocation(label = "Sydney", latitude = -33.9, longitude = 151.2)),
                fetchCurrentWeather = { _, _ -> kotlin.Result.success(weather().copy(iconCode = "01n")) },
                postNotification = { posted += it },
            ).doWork()

            assertEquals(PetMood.FAIR, posted[0].mood)
            assertEquals(false, posted[0].southernHemisphere)
            assertEquals(PetMood.NIGHT, posted[1].mood)
            assertEquals(true, posted[1].southernHemisphere)
        }

    @Test
    fun `my location asks for the place's own name, a saved city keeps its label`() =
        runTest {
            val labels = mutableListOf<String>()
            val fetch: suspend (WeatherUnits, SavedLocation) -> kotlin.Result<CurrentWeather> =
                { _, loc ->
                    labels += loc.weatherRequest.locationLabel
                    kotlin.Result.success(weather())
                }
            val here = SavedLocation(label = "My Location", latitude = 35.96, longitude = -83.92, isCurrentLocation = true)
            logic(savedLocations = listOf(here), fetchCurrentWeather = fetch).doWork()
            logic(savedLocations = listOf(cityByName), fetchCurrentWeather = fetch).doWork()

            assertEquals(listOf("", "Austin, TX"), labels)
        }

    @Test
    fun `a fresh cache is briefed from as it is, without a fetch`() =
        runTest {
            val posted = mutableListOf<WeatherNotification>()
            var fetches = 0
            logic(
                fetchCurrentWeather = { _, _ ->
                    fetches++
                    kotlin.Result.failure(RuntimeException("offline"))
                },
                fetchForecast = { _, _ ->
                    fetches++
                    kotlin.Result.failure(RuntimeException("offline"))
                },
                freshCache = { CachedLocationWeather(weather(cityName = "London"), listOf(forecast())) },
                postNotification = { posted += it },
            ).doWork()

            assertEquals(0, fetches)
            assertEquals(NotificationKind.MORNING_BRIEFING, posted.single().kind)
        }

    // --- helpers ---

    private fun logic(
        savedLocations: List<SavedLocation> = listOf(london),
        units: WeatherUnits = WeatherUnits.IMPERIAL,
        fetchCurrentWeather: suspend (WeatherUnits, SavedLocation) -> kotlin.Result<CurrentWeather> =
            { _, _ -> kotlin.Result.success(weather()) },
        fetchForecast: suspend (WeatherUnits, SavedLocation) -> kotlin.Result<List<DayForecast>> =
            { _, _ -> kotlin.Result.success(listOf(forecast())) },
        hasNotificationPermission: () -> Boolean = { true },
        postNotification: (WeatherNotification) -> Unit = {},
        isDailyWeatherNotificationEnabled: () -> Boolean = { true },
        isBriefingEnabled: Boolean = true,
        isWalkTimeEnabled: Boolean = false,
        isWalkTimeRemotelyEnabled: Boolean = true,
        isWalkCardRemotelyEnabled: Boolean = true,
        hasDog: Boolean = false,
        scheduleWalkTime: (Long) -> Unit = {},
        freshCache: suspend (SavedLocation) -> CachedLocationWeather? = { null },
    ) = NotificationWorkerLogic(
        getSavedLocations = { savedLocations },
        freshCache = freshCache,
        refreshWeather = testLocationWeatherRepository(units, fetchCurrentWeather, fetchForecast)::refreshWeather,
        refreshForecast = testLocationWeatherRepository(units, fetchCurrentWeather, fetchForecast)::refreshForecast,
        hasNotificationPermission = hasNotificationPermission,
        postNotification = postNotification,
        strings = StringsXml,
        isDailyWeatherNotificationEnabled = isDailyWeatherNotificationEnabled,
        isBriefingEnabled = { isBriefingEnabled },
        isWalkTimeEnabled = { isWalkTimeEnabled },
        isWalkTimeRemotelyEnabled = { isWalkTimeRemotelyEnabled },
        isWalkCardRemotelyEnabled = { isWalkCardRemotelyEnabled },
        hasDog = { hasDog },
        scheduleWalkTime = scheduleWalkTime,
        nowEpochSeconds = { NOW },
    )

    private companion object {
        /** A string from strings.xml, as the workers get it. */
        fun string(name: String) = StringsXml.raw(name)

        const val TODAY_LABEL = "Mon, Jan 1"
        const val DAY_START = 1_704_067_200L // Mon, Jan 1 2024, 00:00 UTC
        const val HOUR = 3600L
        const val NOW = DAY_START + 8 * HOUR + 30 * 60 // 8:30 AM

        fun slot(
            hour: Int,
            rain: Int,
            air: AirQuality.Pollutant? = null,
            index: Int = 160,
        ) = HourlySlot(
            timeLabel = if (hour < 12) {
                "$hour AM"
            } else if (hour == 12) {
                "12 PM"
            } else {
                "${hour - 12} PM"
            },
            iconCode = "01d",
            description = "clear",
            temperature = 70.0,
            feelsLike = 70.0,
            windSpeed = 3.0,
            windDeg = 0,
            humidity = 50,
            pressure = 1013,
            units = WeatherUnits.IMPERIAL,
            precipitationChance = rain,
            localHour = hour,
            epochSeconds = DAY_START + hour * HOUR,
            // Unhealthy on the US index by default, the default bad-air band.
            airQuality = air?.let { AirQuality(index, AirQuality.Scale.US, it) },
        )

        /** Rain until 11 AM, then dry. */
        fun wetMorningDryLater() = (8..14).map { slot(it, rain = if (it < 11) 90 else 0) }

        val london = SavedLocation(label = "My Location", latitude = 51.5, longitude = -0.1)
        val cityByName = SavedLocation(label = "Austin, TX", latitude = null, longitude = null)

        fun weather(
            cityName: String = "London",
            temperature: Double = 72.0,
            tempMin: Double = 60.0,
            tempMax: Double = 80.0,
            description: String = "clear sky",
            utcOffsetSeconds: Int = 0,
            conditionMain: String = "Clear",
            cloudPercent: Int = 0,
        ) = CurrentWeather(
            cityName = cityName,
            conditionMain = conditionMain,
            description = description,
            iconCode = "01d",
            temperature = temperature,
            feelsLike = temperature - 2,
            tempMin = tempMin,
            tempMax = tempMax,
            humidityPercent = 50,
            pressureHpa = 1013,
            windSpeed = 5.0,
            windDeg = 180,
            visibilityMeters = 10000,
            cloudPercent = cloudPercent,
            units = WeatherUnits.IMPERIAL,
            utcOffsetSeconds = utcOffsetSeconds,
        )

        fun forecast(
            tempMin: Double = 55.0,
            tempMax: Double = 85.0,
            dateLabel: String = TODAY_LABEL,
            rainChance: Int = 0,
            slots: List<HourlySlot> = emptyList(),
            quarters: List<QuarterHour> = emptyList(),
        ) = DayForecast(
            dateLabel = dateLabel,
            conditionMain = "Clear",
            description = "clear sky",
            iconCode = "01d",
            temperature = 70.0,
            feelsLike = 68.0,
            tempMin = tempMin,
            tempMax = tempMax,
            units = WeatherUnits.IMPERIAL,
            hourlySlots = slots,
            precipitationChance = rainChance,
            quarterHours = quarters,
        )
    }

    /** The outlook's time as the card writes it, and why. */
    private fun WalkOutlook?.shownUntil(): Pair<String, WalkChange>? = (this as? WalkOutlook.Until)?.let { it.time.text() to it.change }

    /** The spell as the card writes it. */
    private fun WalkWindow?.shown(): Triple<String, String?, Boolean>? = this?.let { Triple(it.start.text(), it.endLabel, it.isTomorrow) }
}
