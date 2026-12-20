# Sunny & Misty

![Android CI](https://github.com/tuckercr/weather-android/actions/workflows/android.yml/badge.svg)
![ktlint](https://github.com/tuckercr/weather-android/actions/workflows/ktlint.yml/badge.svg)

A clean, modern Android weather app, where Sunny the dog and Misty the cat act out the forecast.
Track current conditions, an hourly and multi-day forecast, and an animated precipitation radar for
any number of saved cities, see when to walk the dog, get a morning briefing, walk-time nudges and rain alerts, and switch
between metric and imperial units. Built with Jetpack Compose and Material 3.

There is also a native iOS version of the same product, built in Swift and SwiftUI:
[tuckercr/weather-iOS](https://github.com/tuckercr/weather-iOS). The two apps share one design,
one Firebase project and the same Remote Config keys, and new features ship on both.

Originally a coding-challenge project, the app has since been extended as a personal showcase of
Android best practices: clean architecture, unidirectional data flow, Hilt DI, background work with
WorkManager, and CI on GitHub Actions.

## Features

- **Current conditions** for any city: temperature, feels-like, today's high and low (from the
  day's forecast, over all of its hours), humidity, wind
  speed, direction and gusts ("0 mph" and "Calm" when calm), visibility ("Clear" from
  10 km), cloud cover, UV index (daytime, from Open-Meteo), and sunrise/sunset.
- **Pets that react to the weather**: Sunny the dog and Misty the cat, drawn in Compose, whose scene
  and caption follow the conditions (fair, sunny, cloudy, rain, storm, snow, hot, cold, night). A
  clear day follows the Feels Like tile's bands: fair (a pale yellow card and the sun) when it's
  chilly or mild, sunny (amber, Sunny in sunglasses) when it's warm, above `walk_comfort_max_c`,
  and hot from `pet_hot_threshold_c`. Captions
  name them ("Sunny wants puddles. Misty wants a towel."), and at night follow the city's time of
  night (evening, late night, before dawn). A cloudy day under a clear or partly cloudy sky (as
  Misty's View reads it) gets brighter captions than a grey one ("Bit of sun, bit of cloud. Good
  sniffing weather."), and "Nap weather, says Misty." only shows from noon, city time. The caption follows the walk verdict (see **One walk
  verdict** below): when now isn't the time for a walk, captions that suggest one ("Perfect walkies
  weather! Off we go.") are left out. That includes daylight outside the walking hours, when the
  card says there are no more walkies today, and hurricane force wind due later, which the card leads
  with; the dark itself doesn't count, so the night's "one last stroll?" stays. When the reason is one the scene can't show it speaks to
  that instead, in place of a seasonal theme's caption too: bad air by its pollutant ("Smoky air
  today. Quick potty breaks, then back on the sofa."), hot pavement, or a gale and worse. The night
  sky shows the moon's real phase, lit from the other side in the southern hemisphere. Fog, mist
  and haze aren't a mood: the scene draws bands of fog behind and in front of the pets, in place of
  the sun, cloud, moon or frost, on a grey card by day, and the mood under it still dresses the pets
  and picks the caption. So cold fog keeps the scarves and the cold captions, a foggy night the
  night sky, and a grey day in fog gets fog captions ("Misty's kind of weather. Sunny's nose knows
  the way."). Smoky air is drawn the same way, in place of fog (`HeroSmoke`): when smoke (fine
  particles) makes the air bad enough for potty breaks only (`walk_bad_air_band`), brown haze bands
  with the sun dulled to an orange disc behind them, on a toast-brown card by day; at the worst
  band, where the walk card says to stay in, grey ash falls too, on a grey-brown card. OpenWeather's
  own "Smoke" and "Ash" conditions count, for cities without air quality, and a smoky night keeps
  the night sky with the moon behind the haze. Debug builds can show it with
  `adb shell am start -S -n com.fangjet.weather.debug/com.fangjet.weather.MainActivity --es heroSmoke haze`
  (or `ash`; iOS: launch argument `-heroSmoke haze`). Cold on its own shows frost sparkles rather
  than the snow's falling dots.
- **Seasonal themes**: on Halloween (31 October) and Thanksgiving (the fourth Thursday of November),
  by the city's own date, the hero takes the theme's colours and caption, the cards below a warmer
  tint, and the scene the theme's decorations: bats, Misty's witch hat, Sunny's bandana and a
  jack-o'-lantern for Halloween; autumn leaves and a pie for Thanksgiving. The theme's night look
  (night colours, costumes off, the pumpkin lit, the leaves dimmer, no steam on the pie) follows the
  clock, after sunset or before sunrise in the city, whatever the weather, so a rainy Halloween
  evening is still a Halloween night; the pets' weather (the umbrella, scarves) still follows the
  conditions. The night caption shows from sunset on the theme's day: from midnight to sunrise the
  night colours show with the day's caption. A costume replaces only what it covers on its own pet
  (the witch hat Misty's head, the bandana Sunny's scarf), and the umbrella is drawn in front of the
  hat. Themes are data (the shared rules' `SeasonalThemes.BUILT_IN_JSON`, replaceable from Remote Config
  `seasonal_themes`): a decoration name this version can't draw is skipped, keeping the rest of the
  theme and the list.
- **Best Walk Time** card: "Now is a great time", the next good hours ("11 AM to 1 PM"), or "Not a good
  day for walkies" when nothing in the next 24 hours qualifies. A good hour is under 30% rain
  chance (the chance as the hourly strip shows it, so 25% counts as 30%; from 60% shown it's
  "rain", below that "maybe rain"), at a comfortable feels-like temperature, within walking hours and in daylight, and
  below the warm-pavement limit (estimated, with Open-Meteo); when it is raining now, now never counts,
  whatever the hourly forecast says. Where there's a 15-minute forecast (Open-Meteo cities), it
  has the last word on rain now, as the next-rain line does: rain falling in it counts as raining
  now even when the reading lags the shower ("Rain for the next 2 hours"), and the hero shows it too
  (its mood, caption, icon and words: "light rain"); dry in it leaves the hour under way's rain
  chance out, so "Rain starting around 3:15 PM" doesn't rule out a walk before it, and a walk now
  is good until then ("Good until 3:15 PM, then rain."), and good again from when the 15-minute
  forecast has it stopping, through the walkable hours after ("Good again 3:45 to 6 PM."), but only
  for an hour or more: a shorter gap between showers is skipped for the next walkable hour's spell. When it
  doesn't stop within its 2 hours, "Good again" is the hourly forecast's next walkable hour after
  them, so the two forecasts can't disagree ("Good again 7 to 9 PM."). Times on the hour read "3 PM", as the hours do, here and on the next-rain line and the rain alert. A storm hour
  keeps its chance, and the reading's own rain always counts. The best time is shown as its spell of good hours, up to the
  first hour that isn't good ("11 AM to 1 PM", "5 to 8 PM"; "Around 8 AM" when the forecast ends
  first). The card is about today's walks: only at night, with no good hours left today, does it
  look to tomorrow ("Tomorrow 7 to 10 AM", judged in the city's own UTC offset). With no time to
  give it says "Not a good day for walkies" before noon (city time), "No more walkies today" after,
  and at night "No walkies tomorrow either"; by day the caption says why, even when it's only a
  wait ("Rainy out.", "Chance of showers.", "Too chilly out."). The next spell today is a second option for people who can't go
  then: "Or 5 to 8 PM." (the title becomes "Best Walk Times"). After a walk now whose good spell ends
  within 6 hours, it's "Good again 5 to 8 PM." When now is only a wait, the caption says what's
  better by the best time: "The rain's gone by then.", "Cooler by then.", "Calmer by then." The paw is tinted by the rating, and a caption
  gives the reason when it's more than a wait: the pavement now ("Paw check: about 55° now. Too hot
  for paws."), heat or cold, the air by its pollutant ("Smoky air. Potty breaks only.", "High
  ozone", "Dusty air"), a gale ("Gale force winds. Potty breaks only.") or thunderstorms. At
  hurricane force (in the reading, or in the hour under way's forecast, since the reading can lag a
  storm) the card becomes a "Danger" warning ("Hurricane force winds. Stay inside, away from the
  windows."), shown even without a dog. The Wind tile then shows the forecast's wind and direction
  too, rather than a breeze from the reading beside it. Hurricane force wind forecast in the next 6 hours,
  or later in the city's day (as the morning briefing warns of it), is a warning about later, not the verdict on now: the card says "Hurricane force winds from 6 PM /
  Get everyone inside before then." with the same Danger look and for everyone, while the rating,
  the hero and the caption for now stay on the hour under way. Likely thunderstorms (60% or more)
  in the next 6 hours, when there are none now, add "Storms from 4 PM." to the caption (the
  morning briefing names storms for the whole day, being the day's summary, while the card keeps to
  the next 6 hours about now; they never contradict, the card just names them later) ("Too hot
  for paws. Storms from 4 PM."), unless it already reads "Good until 4 PM, then storms.". Users can turn it off in Settings (*I have a
  dog*, which hides the Paw Check tile too), and `walk_card_enabled` hides it remotely.
- **Bad air in the walk planner**: hours at US "Unhealthy" or worse (Europe's "Poor" and up) are
  never suggested. The band is tunable with `walk_bad_air_band`.
- **One walk verdict**: `walkCheckFor` (`ui/pets/WalkCheck.kt`) judges an hour once, and the hero's
  caption, the walk card, the Air Quality tile's note and the notifications all read it, so they
  can't disagree. The screen gets it from `WeatherForecastViewModel.walkAdvice`, and the notification
  worker from the same `walkAdviceForReading`. Each factor has a small rule and a level, and the worst one wins:

  | Level | When |
  |---|---|
  | Great | Nothing in the way |
  | Fine | A walk, with a caveat: air one band short of bad, for older and flat-faced dogs |
  | Wait | Rain or snow, a near gale (Beaufort 7), pavement getting hot, feels-like outside the comfort range, dark or outside the walking hours |
  | Potty breaks only | Pavement too hot, too hot or too cold for pets, bad air (`walk_bad_air_band`), a gale (Beaufort 8) |
  | Stay in | Dangerously hot pavement, the worst air band, thunderstorms, storm force wind (Beaufort 10) |
  | Danger | Hurricane force wind (Beaufort 12) or gusts now |

  The reason carries its detail (the pollutant, the wind's force, the pavement's band) for each
  screen to word. At the same level storms come first, then rain and snow, wind, the pavement,
  heat, the air, cold and the dark. A walk now is fine or better; the hour under way is judged by
  the current reading's feels-like, condition, wind and gusts (with the worse of rain now and the
  hour's storms), the rest by the forecast. With `air_quality_enabled` off the air is left out, even
  from a forecast cached before it went off, and without a dog (*I have a dog* off) so is the
  pavement.
- **Next rain** line under the top card, only when rain or snow is due in the next 2 hours: "Rain
  starting around 3:15 PM", "Rain stopping around 4:30 PM" or "Rain for the next 2 hours", from
  Open-Meteo's 15-minute forecast (0.1 mm in 15 minutes counts; it stops after 30 dry minutes).
  Rules in `util/NextRain.kt`. `next_rain_enabled` hides it remotely.
- **Hourly strip** with the next 24 forecast slots (hours from Open-Meteo, 3-hour slots on the
  OpenWeatherMap fallback): time, condition icon and temperature, with the rain chance (hidden
  under 10%, otherwise to the nearest 10%, as everywhere in the app) under a smaller icon in the
  icon's own space. Every hour is the same height, so the card never changes height with the rain
  and never ends in a gap. Hours that have
  already passed are dropped at display time (`fromCurrentSlot`), so a cached forecast or an app
  left open never shows or advises on past hours. `hourly_forecast_enabled` hides the strip
  remotely.
  The strip's edges fade out (24 dp) where there are more hours to scroll to: the end until the
  last hour, the start once it's scrolled away from the first, and neither when every hour fits.
  It's a mask on the hours (`ui/EdgeFade.kt`), so it works on every card colour and theme.
  Each sunrise and sunset still to come sits between the hours it falls between, as a slim
  marker: the time ("6:50", the hours either side give AM or PM), a sun on the horizon with an
  arrow up or down, and a thin line. The times are Open-Meteo's daily sunrise and sunset, so the
  evening's strip has tomorrow's sunrise; a day without one (polar day or night) has no marker.
  Cities on the OpenWeatherMap fallback only have today's, from the current reading. TalkBack
  reads "Sunset, 6:50 PM". Rules in `util/SunEvents.kt`.
- **Rain outlook** card straight after the hourly strip (before TODAY on phones, before the radar on
  tablets and in landscape): the chance of rain for each of the next 10 hours as bars, with a dashed
  line at 50%. The headline says when rain is likeliest ("Rain likely around 4 PM" from 60%, where the walk card's "then rain" starts too, "A
  chance of rain now" below that), and the detail when it dries up ("Drying out after 7 PM." or
  "The chance stays up past 12 AM.") and, from 0.5 mm (0.01 in), how much falls in all ("About 2.5
  mm in all."). Tap a bar for its hour, chance and amount. The hourly icon comes from Open-Meteo's
  best single model and the chance from its ensemble, so they can disagree; the chart shows the
  outlook plainly. It reads each hour's chance as the hourly strip shows it (to the nearest 10%,
  nothing under 10%), for the bars, the 20% minimum and "likely", so a 55% hour is a 60% bar. It only
  appears when some hour reaches 20%, and then takes the place of the next-rain line, using its
  words as the headline. Rules in `util/RainOutlook.kt`;
  `rain_outlook_enabled`, `rain_outlook_hours` and `rain_outlook_min_chance` tune it remotely.
- **Today tiles**: Feels Like, Wind, Fluff Factor, Paw Check (with a dog) and Air Quality in pairs, then
  Daylight (with the UV index) and Misty's View (the sky and how far she can see; after dark,
  Misty's line is about the stars or the streetlights instead, unless she can't see past the
  garden) across the full width. An odd tile out, usually Air Quality when Paw Check is showing,
  takes the full width rather than leaving a gap.
- **Feels Like** tile: the feels-like temperature with its band beside it (Cold, Chilly, Mild, Warm
  or Hot), a five-colour bar and how far it is from the actual temperature ("8° warmer than it is",
  or "Same as it is" within a degree). The bands come from the pets' thresholds in Remote Config:
  Cold and Hot at `pet_cold_threshold_c` and `pet_hot_threshold_c`, Mild across the walk comfort
  range, and Chilly and Warm between. The bar's end bands reach 10 °C past the pets' limits.
- **Wind** tile: the speed beside a windsock drawn in Compose, which hangs limp when it's calm and
  lifts steadily until it flies straight out from a strong breeze (24 mph, 10.8 m/s). Underneath,
  where the wind comes from ("From the SW") and the gusts when they're at least 5 mph (2.2 m/s)
  above the wind ("From the SW, gusts 24"); "Calm" when there's none. TalkBack also hears the
  Beaufort name ("moderate breeze"). Gusts come with the current reading from both providers.
- **Paw Check** tile (with a dog): the estimated temperature of dark pavement in direct sun ("About
  128 °F"), five paws from icy to dangerous with the pavement's own full size and colour (blue,
  green, orange, red and maroon), and a line about paws ("Too hot for paws"). Icy and below freezing
  share the blue paw, safe and fine underfoot the green one. The limits are the `walk_*_pavement_c`
  Remote Config keys.
- **Fluff Factor** tile: the humidity with the dew point under it ("Dew point 50°"), beside Misty,
  whose fur goes from sleek to full floof as it gets muggy, and her line about it. Mugginess goes by
  dew point, since humidity alone rises and falls with the temperature: Sticky from 16 °C / 61 °F
  ("Misty's fluffing up"), Muggy from 18 °C / 64 °F ("Puffy fur, panting pup", or "Misty's getting
  puffy" without a dog) and Soupy from 21 °C / 70 °F ("Misty has gone full floof"). Below that it's
  Dry under 35% humidity (static sparks, "Dry air, static fur") and Comfy otherwise ("Misty's fur
  is behaving").
- **Air Quality** tile: the index on the city's scale (Europe's for cities on a European clock, the
  US one elsewhere), its band on a six-colour bar, and what it means for a walk, or for people
  without a dog. TalkBack also reads the main pollutant: the one with the highest index, except that
  particles are dust ("coarse particles") when PM2.5 is under a third of PM10 by mass, since a dust
  storm can push PM2.5's index off the scale while PM10 gets none. The walk card, hero and
  notifications name it ("Smoky air", "Dusty air", "High ozone"). It comes from Open-Meteo's hourly
  air quality forecast for three days, asking only for the city's own scale, which keeps it to one
  Open-Meteo API call: the cached hours' scale lets the request go alongside the forecast, whose
  time zone confirms it; with nothing cached it waits for that time zone, and asks for both scales
  when there's none.
  It changes slowly, so it's fetched at most every 3 hours: a forecast refresh (pull to refresh
  and retry included) reuses the city's last air quality while it's under 3 hours old, on the same
  scale and still covers the next 24 hours. It's cached per city, apart from the forecast and
  whatever the units, so it shows offline too. `air_quality_enabled` switches it off.
- **Update prompts**: below `android_min_supported_version` the app shows only "Time for an update";
  below `android_min_recommended_version` a banner offers the update, and *Not now* hides it for a
  week. Both open the Play Store listing.
- **Ratings prompt**: Play's in-app review sheet, never a button, asked for at a happy moment (the
  walk card's "Now is a great time", or the pets sunny or fair by day) for someone who keeps coming
  back: at least `review_prompt_min_days_installed` days after install and
  `review_prompt_min_active_days` different days with the weather screen shown. Only with fresh
  weather on the screen and nothing over it (Settings, Add location, a day's details, the update
  banner), nothing bad in the walk verdict, and after the moment has stayed on screen for
  `review_prompt_delay_seconds`. Not in a visit that a permission request or another dialog
  interrupted, nor (unless `review_prompt_on_notification_open`) one that started from a
  notification. At most once per version, `review_prompt_cooldown_days` apart and
  `review_prompt_max_requests` times in all. Play decides whether the sheet actually shows and never
  says, so the counts are of asks. Off until `review_prompt_enabled` is turned on. Same rules as iOS
  (`domain/ReviewPrompt.kt`, `model/ReviewPromptViewModel.kt`).
- **Weather icons** bundled as vector drawables, drawn in the pets' style with their navy outline so
  they read on light and dark cards. Night icons show the moon's phase for that hour, worked out
  from the date (no API).
- **Multi-day forecast** shown inline, aggregated to the city's local-timezone days with tappable
  day details: each hour's temperature and rain chance. `week_forecast_enabled` hides the rest of
  the week's day rows remotely.
- **Rain probability** surfaced per hour and per day.
- **Animated radar**: a RainViewer precipitation loop (recent past plus short-range nowcast) over
  an OpenStreetMap base, with a timeline scrubber, colour legend, play/pause, and an
  "© OpenStreetMap contributors · Radar by RainViewer" credit linked under the map. The timeline is
  refetched once it is 10 minutes old (on resume and while the screen stays resumed), and the whole
  section can be switched off remotely with `radar_enabled`. RainViewer has no radar for much of
  Africa, central Asia and the oceans, where its tiles are simply empty: its coverage layer is drawn
  over the map at 35% so those areas are dimmed, and when the city itself is outside it a "No radar
  here" label sits in the middle of the map. If the coverage layer doesn't load, the card shows as
  before.
- **Multiple saved cities** with a scrollable tab row (once two or more are saved) and a Manage
  Locations screen: tap a city to make it active, drag to reorder (TalkBack users get Move up and
  Move down actions), or remove it.
- **Current location** resolved with one tap via fused location services.
- **Local time everywhere**: forecast days, hourly slots, sunrise/sunset, and the radar all render
  in the selected city's timezone.
- **Notifications** for one city, My Location when it's saved and otherwise the first in the list,
  each with its own switch in Settings and its own Android channel:
  - *Morning briefing* at 8:30 AM device time (on): "52° and partly cloudy in Knoxville / High
    70°, low 45°, 60% chance of rain. Sunny's picked 1 PM for a walk." The walk sentence only comes
    with a dog at home, and not while `walk_card_enabled` hides the walk card; the rain chance from 40%. Up to the end of the day,
    hurricane force wind replaces the walk sentence, and is said without a dog too: "Hurricane force
    winds. Stay inside, away from the windows." now (in the current reading or the hour under way's
    forecast, as on the walk card), or
    "Hurricane force winds from 2 PM. Get everyone inside before then." later. Otherwise likely
    storms in a later hour add "Storms from 4 PM." before the walk sentence, for everyone.
  - *Walk time* (only with a dog): the morning run plans a nudge for the day's best walk time, which
    checks again when it's due and only goes if now is still a great time (and there's still a dog),
    once a day at most. Turning Walk time on, or saying there's a dog, after 8:30 plans today's
    nudge straight away from the cached forecast, when the best time is still ahead:
    "Time for a walk / 52° and partly cloudy in Knoxville. Sunny's waiting by the door." Bad air
    left today adds "Smoky air today, so a short one." The walk card's own warning adds "Hurricane
    force winds from 4 PM, so be back by then." instead (hurricane force wind in the next 6 hours or
    later that day), or else likely storms in the next 6 hours "Storms from 4 PM, so be back by
    then.", so the nudge never says less than the card.
  - *Rain alerts* (off): the background refresh alerts up to an hour before rain or snow starts,
    from the 15-minute forecast, between 7 AM and 9 PM city time, once per shower. With a dog it
    says "Walk now or wait it out." only when nothing but the rain rules a walk out by the walk
    card's rules (not in the dark, heat, hot pavement, bad air, wind or storms) and the walk card is
    on (`walk_card_enabled`), and otherwise "Misty's staying in.", as without a dog. Switched off for
    everyone in the first release (`rain_notifications_enabled`), since an alert depends on a
    refresh landing in the hour before the rain.
  `daily_weather_notifications_enabled` switches the briefing off remotely.
- **Unit selection**: System default, Celsius (metric), or Fahrenheit (imperial), chosen in
  Settings. Visibility follows in miles or km (see [Units](#units)).
- **Offline-first**: per-city caching paints instantly, then refreshes silently in the background,
  with cached-data fallback, pull-to-refresh, and inline retry when the network fails. The data
  also refreshes on returning to the foreground (throttled by `foreground_refresh_min_minutes`) and
  every 30 minutes while the screen stays open, and every refresh moves the clock on, so a screen
  left on overnight keeps up.

## Screenshots

| Pets, walk time & hourly | Today tiles & air quality | Radar & rest of week | Day detail | Settings |
|---|---|---|---|---|
| ![Sunny and Misty in the sun on a clear day in Tokyo, with "Now is a great time" and the hourly strip](./screenshots/current.png) | ![Today's tiles in Alice Springs: feels like, wind, Fluff Factor and Paw check at about 146°, dangerously hot, in pairs, then Air quality and daylight across the full width](./screenshots/today.png) | ![Animated RainViewer radar with rain over Japan, and the rest of the week](./screenshots/forecast.png) | ![Hour-by-hour temperature and rain chance for a day](./screenshots/day.png) | ![Settings with units, I have a dog and notifications](./screenshots/settings.png) |

On tablets and in landscape, the pets sit beside today's details and the week splits into two columns:

![Phone in landscape on a rainy day, with the pets beside today's details](./screenshots/landscape.png)

![Tablet in portrait: Kanazawa in drizzle, with the pets beside today's tiles, then the hourly strip and the rain chart](./screenshots/tablet.png)

## Getting started

0. The shared rules come from GitHub Packages, which needs a GitHub token with `read:packages`:
   add `gpr.user` (your GitHub username) and `gpr.key` (the token) to `~/.gradle/gradle.properties`.
   Or check out [sunny-misty-shared](https://github.com/tuckercr/sunny-misty-shared) next to this
   repo, and Gradle builds it from there.
1. Create a free API key at [openweathermap.org](https://openweathermap.org/api).
2. Add it to `local.properties` (never committed to source control):
   ```
   OWM_API_KEY=your_key_here
   ```
3. For a release, also add the Open-Meteo commercial plan's key (from the subscription email or
   the [customer portal](https://dashboard.open-meteo.com/login)):
   ```
   OPEN_METEO_API_KEY=your_key_here
   ```
   With it, Open-Meteo requests go to the customer hosts (`customer-api.open-meteo.com`,
   `customer-air-quality-api.open-meteo.com`) with the key as `apikey`. Without it they go to the
   free hosts, which are for non-commercial use only: fine for debug builds.
4. Build and run. New OpenWeather keys may take up to 2 hours to activate.

The keys are injected at build time into `BuildConfig.OWM_API_KEY` and
`BuildConfig.OPEN_METEO_API_KEY`. On GitHub they are stored as the `OWM_API_KEY` and
`OPEN_METEO_API_KEY` Actions secrets and injected automatically, so no key lives in the repository.
Remote Config's `openweather_api_key` and `open_meteo_api_key` can replace either key without an
update.

Firebase is optional: without `app/google-services.json` the app builds and runs normally, with
Remote Config falling back to its in-app defaults and analytics and crash reporting doing nothing.
See [Firebase setup](#firebase-setup) to wire it up.

Debug builds install as `com.fangjet.weather.debug` (version name suffixed `-debug`), so they sit
alongside the Play build and report to their own Firebase app.

The app supports Android 10+ (minSdk 29) and targets SDK 37. From the command line:

```bash
./gradlew assembleDebug                   # debug APK
./gradlew test                            # JVM unit tests (:app and :weather-api)
./gradlew :app:connectedDebugAndroidTest  # Compose UI tests on a device or emulator
./gradlew ktlintCheck                     # code style
```

### Release builds

Release builds are minified and resource-shrunk with R8, and signed with the keystore that
`local.properties` names in `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD`.
A release APK or bundle won't build without those or without `OWM_API_KEY` and `OPEN_METEO_API_KEY`:
the build stops at the start and lists what's missing, rather than producing an unsigned app, one
with no weather or one using Open-Meteo's free, non-commercial hosts. Debug
builds, tests and lint don't need them. CI writes these from the `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`,
and `KEY_PASSWORD` Actions secrets when they are set, and uploads the debug and release APKs as
build artifacts.

### Play Store

[`screenshots/play-store/`](screenshots/play-store/) holds the store screenshots, taken on an
emulator with a clean status bar:

- Phone, 1080 × 1920 (9:16; Play rejects anything longer than 2:1, so not the Pixel's 1080 × 2400).
  Upload in this order: `01-welcome`, `02-today` (Tokyo, "Now is a great time"),
  `03-hot-pavement` (Alice Springs, Paw check about 146°, dangerously hot), `04-tiles`,
  `05-night` (Los Angeles at night, with tomorrow's walk times and a second option),
  `06-radar-week` (rain over Japan), `07-day-detail`, `08-settings`. Retaken 11-18 with the
  1.0.5 release build (the one on Google Play), live weather and a 9:41 demo status bar.
- Tablet, on the Medium_Tablet emulator: `tablet-01` (1600 × 2560, portrait, Kanazawa in drizzle)
  and `tablet-02` (2560 × 1600, landscape, Beijing with very unhealthy air: "Smoky air. Potty
  breaks only."), for both the 7-inch and 10-inch tablet slots.

## Architecture & tech stack

The weather and walk rules (walk times, Paw Check, pet moods, seasonal themes, stale readings, the
rain outlook, today's tiles, the review prompt) and the weather models are shared with the iOS app
through Kotlin Multiplatform, in
[tuckercr/sunny-misty-shared](https://github.com/tuckercr/sunny-misty-shared). This app keeps the UI,
the wording, networking, storage and background work.

| Layer | Choice | Notes |
|---|---|---|
| Shared rules | Kotlin Multiplatform ([sunny-misty-shared](https://github.com/tuckercr/sunny-misty-shared)) | The JVM library from GitHub Packages, or the checkout next to this one (composite build) |
| UI | Jetpack Compose + Material 3 | Single-Activity, screen-level composables, light/dark |
| State | `StateFlow` + `collectAsStateWithLifecycle` | Unidirectional data flow |
| DI | Hilt | Repositories and ViewModels are injected |
| Navigation | Compose Navigation | String route constants in `WeatherDestinations` |
| Background work | WorkManager | Periodic weather refresh (and rain alerts) + the 8:30 AM briefing and walk-time nudge |
| Networking | Retrofit + OkHttp + kotlinx.serialization | Suspend functions, no RxJava |
| Radar | RainViewer + OpenStreetMap tiles | Animated precipitation loop stitched on a Compose `Canvas`; frame speed via Remote Config |
| Images | Coil, vector drawables | Coil loads the radar and base-map tiles; the weather icons are bundled vector drawables |
| Persistence | DataStore Preferences | Onboarding flags, saved cities, active city, unit override, the walk card and *Share usage statistics* settings, per-city cache, the ratings prompt's counts |
| Analytics | Firebase Analytics, Remote Config, Crashlytics | Optional; no-op without `google-services.json`. No advertising ID; user opt-out and a remote kill switch; Crashlytics in release builds only |
| Modules | `:app`, `:weather-api` | API DTOs, parsing, and the weather, geocoding, and radar repositories split into `:weather-api`, which stays free of Firebase (`ForecastSourcePolicy` carries `open_meteo_enabled` in from the app) |
| Data sources | OpenWeatherMap `/weather` & `/forecast` + Geocoding; Open-Meteo 7-day hourly forecast; RainViewer radar frames; OpenStreetMap tiles | OpenWeatherMap free tier; Open-Meteo Standard plan (commercial, 1M calls a month, `OPEN_METEO_API_KEY`); RainViewer and OpenStreetMap need no key |
| CI | GitHub Actions | ktlint, Android Lint, JVM unit tests, debug and release builds, and Compose UI tests (API 34 emulator) on every push to and pull request against `master` |

## App flow

1. **Loading**: reads onboarding state from `DataStore` and routes to the right screen.
2. **Onboarding**: first launch walks through Welcome, notification permission, and location
   permission. Existing installs are migrated so they are never re-prompted.
3. **Current Weather**: shows the active city's conditions, an hourly strip, an animated
   precipitation radar, the pets and best walk time, and the upcoming days inline. Switch between
   saved cities with the tabs or pull to refresh. On My Location, pull to refresh reads the phone's
   position first, whatever the 15-minute limit, so My Location moves (by the usual 1 km rule)
   before its weather is fetched; otherwise My Location re-reads the position at launch and on each
   return to the app, at most every 15 minutes. With no locations yet, it offers *Add location*.
   For cities with coordinates the conditions are Open-Meteo's current reading for the spot, so
   they agree with the hourly strip; OpenWeatherMap's `data/2.5/weather` reading is the backup
   when Open-Meteo fails or `open_meteo_enabled` is off, and serves cities saved by name only. My
   Location is named by the phone's own lookup (Android's `Geocoder`): the town, else the county,
   else the state, kept until My Location moves 1 km (`DevicePlaceNames`), and "My Location"
   when the lookup fails.
4. **Add location**: a full screen, opened from *Add location* in Manage Locations or on the empty
   weather screen, and closed with its X. Results from the
   [Geocoding API](https://openweathermap.org/api/geocoding-api) appear right under the field, the
   name above its state and country, with the letters typed so far in bold. Tapping a row adds it
   (its coordinates are saved, so the result is unambiguous). The button above the keyboard says
   what it will do, and the keyboard's Search key does the same: "Add Malmö, SE" adds the first row
   named what was typed (accents ignored, so "Malmo" finds Malmö). Otherwise it asks "Pick a town
   or city from the list", as it also will when a row above the match has 20 times its population,
   so "Nas" never adds Nås, Sweden (results with populations come with the planned Open-Meteo
   search; OpenWeather's have none). A place already saved (the same label, or within 2 km; My Location aside)
   is marked *Saved* and its button reads "Go to London, GB", which shows its weather. If the search
   fails (offline, say), the button adds the typed name and its coordinates are looked up later.
   *Add My Location* shows while My Location isn't saved. After adding, the app goes back to where
   it was opened from; Manage Locations confirms with "Malmö added". Without location access it
   asks first, every time: Android doesn't say when it has stopped showing its dialog (after a
   second "Don't allow", or "Don't allow" in system settings) or started again ("Ask every time"),
   so the request is the test. A refusal that comes back within 350 ms had no dialog, so it opens
   the app's page in system settings instead, and My Location is added on return if location was
   allowed there. Onboarding's *Use my location* works the same way; coming back without allowing
   it moves on to entering a city.
5. **Forecast**: cities with coordinates use [Open-Meteo](https://open-meteo.com) (true hourly,
   with UV); cities without coordinates, or all cities when the `open_meteo_enabled` Remote Config
   switch is off, use OpenWeatherMap's `data/2.5/forecast` (free tier, 3-hour slots). Each calendar
   day shows the slot closest to local noon, plus the daily high/low and rain chance derived from
   all slots; tapping a day opens its full hourly breakdown.
6. **Radar**: RainViewer radar frames (recent past plus short-range nowcast) are stitched over an
   OpenStreetMap base and animated, with a scrubber, legend, and OpenStreetMap / RainViewer credit
   caption. All frame times display in the selected city's timezone. RainViewer publishes a frame
   every 10 minutes, so a timeline that old is refetched on resume and every 10 minutes while the
   screen is resumed; the current loop stays on screen during the refresh, and a failed refresh
   keeps it. RainViewer's coverage layer (fetched once per city) dims the areas it has no radar
   for, and "No radar here" shows when the city is one of them.
7. **Settings**, top to bottom:
   - **My Pets**: *I have a dog* turns on the walk card, the Paw Check tile, the briefing's walk
     sentence and the Walk time notification ("Walk times, pavement checks and walk reminders").
     The Walk time notification channel is only created once there's a dog, and never deleted.
   - **My Locations**: *Manage Locations* to reorder and delete locations, with *Add location* under
     the list. A bell marks the location notifications are for: My Location, otherwise the top
     location. The city tabs on the main screen choose which city it shows.
   - **Notifications**: a row showing how many are on ("2 on", or "Off"), which opens its own
     screen: a link to the app's system settings while notifications aren't allowed, then a switch
     for each kind (*Morning briefing*, *Walk time*, *Rain alerts*). Walk time only shows with a
     dog, and a kind switched off in Remote Config is hidden. A hidden switch keeps its value.
     With a My Location saved, *Follow my location* (off) lets the background refresh and the
     8:30 run move My Location to where the phone is first, so notifications follow you even when
     the app is closed; a move made while the app is open shows at once. Otherwise My Location only
     moves while the app is open. Turning it on
     explains why (Play's required disclosure), then asks for "Allow all the time", which opens
     the app's location page in system settings; with that already granted it just turns on. It
     shows on only while that's granted. Off, the background runs don't read the location at all.
   - **Location**: permission status in Android's words ("Location allowed all the time" or "only
     while using the app"), or a link to the app's system settings.
   - **Units**: System default, Celsius (°C) or Fahrenheit (°F).
   - **Cache**: clear cached data.
   - **Privacy**: *Share usage statistics*.
   - **About**: the OpenWeather and Open-Meteo attributions, the
     [privacy policy](https://sunnyandmisty.com/privacy), the [terms of use](https://sunnyandmisty.com/terms),
     and the version at the bottom ("Version 1.0.0" for build 1,
     with "· Debug build" in debug builds).
8. **Notifications**: WorkManager runs the 8:30 AM briefing (unless `daily_weather_notifications_enabled`
   is off), which also plans the one-off walk-time nudge, and refreshes
   the notification city's cached data (My Location when saved, otherwise the first city), and the city tab last viewed when it's another one, in the background every `weather_refresh_interval_minutes`; the
   schedule survives reboots. Background runs (the refresh, the 8:30 run and the walk nudge) skip a
   city whose current reading and forecast were both fetched less than 30 minutes ago, in the user's
   units, and use its cache as it is (the rain alert and notifications still read it). Each city's
   fetch times are kept with its cache, the reading's and the forecast's apart; a cache without them
   counts as old. Refreshes in the app (returning to it, pull to refresh, switching cities) always
   fetch.
9. **Error handling**: network failures, HTTP errors, empty API keys, and malformed payloads all
   surface as inline error messages with *Retry* where appropriate.

### Trying notifications

Debug builds only (`app/src/debug`), from a computer with the phone on adb, to see each kind without
waiting for 8:30 or the weather. Release builds don't include it, and only the shell can send it
(the receiver needs `android.permission.DUMP`). Notifications must be allowed in the app.

**Samples** post made-up weather for the real notification city (My Location, otherwise the top
city) through the real posting code, so the look, the pet picture, the channel and the tap are all
real. The text follows *I have a dog* the way the real ones do.

```bash
adb shell am broadcast -n com.fangjet.weather.debug/com.fangjet.weather.DebugNotifications --es mode sample --es kind briefing
adb shell am broadcast -n com.fangjet.weather.debug/com.fangjet.weather.DebugNotifications --es mode sample --es kind walk
adb shell am broadcast -n com.fangjet.weather.debug/com.fangjet.weather.DebugNotifications --es mode sample --es kind rain
adb shell am broadcast -n com.fangjet.weather.debug/com.fangjet.weather.DebugNotifications --es mode sample --es kind snow
```

**The real workers** run now, with live weather and the real rules, so they may post nothing: the
walk nudge only when it's a great time for a walk right now (and there's a dog, and no nudge has gone today), rain only when the
15-minute forecast has rain within the hour, between 7 AM and 9 PM.

```bash
adb shell am broadcast -n com.fangjet.weather.debug/com.fangjet.weather.DebugNotifications --es mode run --es kind briefing
adb shell am broadcast -n com.fangjet.weather.debug/com.fangjet.weather.DebugNotifications --es mode run --es kind walk
adb shell am broadcast -n com.fangjet.weather.debug/com.fangjet.weather.DebugNotifications --es mode run --es kind rain
```

`run briefing` is the 8:30 run, so it also plans that day's real Walk time nudge. With more than one
device connected, add `-s <serial>` after `adb`. Forcing the scheduled job with
`adb shell cmd jobscheduler run` doesn't work: WorkManager won't run work before its time.

### Trying the ratings prompt

Debug builds can ask once per launch, a few seconds after the weather shows, whatever the counts and
Remote Config say (iOS: launch argument `-reviewPromptForce YES`). `-S` stops the app first, so this
is a fresh launch:

```bash
adb shell am start -S -n com.fangjet.weather.debug/com.fangjet.weather.MainActivity --ez reviewPromptForce true
```

The app asks and logs `review_prompt_requested`, but Play only shows the real sheet to an app
installed from Play, so a debug build installed with adb gets nothing. To see the sheet, install a
release build from the internal test track (or internal app sharing), with the `review_prompt_`
keys loosened by a Remote Config condition that only matches the testers (the debug extra doesn't
reach a release build): the internal track has no quota, so the sheet shows every time it's asked,
unless the Play account has already reviewed the app.
Production installs are rationed by Play, whatever the app asks.

## Analytics & privacy

Sunny & Misty reports a handful of **anonymous app-usage events** and **user properties**:
nothing about where you are, which cities you save, what you type, or what the weather is. Every
parameter is a fixed category. The whole catalogue is the `log…` functions and `setUserProperties`
in [`AnalyticsRepository`](app/src/main/java/com/fangjet/weather/analytics/AnalyticsRepository.kt),
with the values in [`AnalyticsValues.kt`](app/src/main/java/com/fangjet/weather/analytics/AnalyticsValues.kt)
and the user properties in
[`AnalyticsUserProperties.kt`](app/src/main/java/com/fangjet/weather/analytics/AnalyticsUserProperties.kt),
so the privacy policy can be checked against the code line by line. Names and values are the same
on iOS, so both platforms report into the same dashboards.

| Event | Parameters | When |
|---|---|---|
| `onboarding_step` | `step` (`welcome`, `dog`, `notifications`, `location`) | An onboarding screen was shown (once per step per showing) |
| `onboarding_complete` | `has_dog` (`yes`, `no`), `notifications` and `location` (`granted`, `denied`, `skipped`) | The last onboarding step (location) finished or was skipped. `granted`: the permission is held at the end; `denied`: asked during onboarding and refused; `skipped`: never asked ("Not now", "Enter a town or city manually"). If the app was restarted mid-onboarding and the answer is unknown, it's `granted` when held, otherwise `skipped`. Below Android 13, notifications count as `granted` while they're on for the app |
| `city_added` | `source` (`suggestion`, `typed_match`, `typed_name`, `my_location`), `provider` (`open_meteo`, `openweather`) | A new location was saved (re-adding an existing one doesn't count): a row tapped, Add or the keyboard's Search key taking the row named what was typed, the typed name saved with no list (offline), or My Location (Add My Location, onboarding, or the weather screen adding it once access turns up). `provider` is the search that found it; Android's search is OpenWeather's, so it's `openweather`. Never which place |
| `settings_opened` | None | Settings opened from the weather screen |
| `permission_changed` | `permission` (`notifications`, `location`, `location_always`), `result` (`granted`, `denied`), `from` (`settings`, `add_my_location`, `follow_my_location`) | Outside onboarding, the app asked for a permission and the answer came back: a system dialog, or a trip to the app's page in system settings. `settings`: the Settings and Notifications rows for location or notifications that are off, which open that page; `add_my_location`: Add My Location on Add location; `follow_my_location`: the Follow my location switch asking for "While using the app" and then "Allow all the time". Not logged when nothing was asked (already allowed) |
| `notification_opened` | `kind` (`briefing`, `walk`, `rain`) | The app was opened by tapping the morning briefing, a walk nudge or a rain alert. Each notification's tap carries its kind; it's logged once per tap, not again on rotation or when reopened from Recents |
| `weather_error` | `error_key` (`offline`, `rate_limited`, `server_error`, `city_not_found`, `missing_api_key`, `bad_api_key`, `generic`), `provider` (`open_meteo`, `openweather`), `request` (`current`, `forecast`, `air_quality`) | A request to a weather service failed |
| `review_prompt_requested` | `moment` (`great_walk`, `pleasant_weather`), `request_number` (a whole number: 1 for the first ask) | The app asked Play for the review sheet at a happy moment. Play doesn't say whether it showed or what was given |

**`weather_error` changed meaning** with `provider` and `request`. It used to be logged by the weather
screen when a current-weather or forecast load failed. It is now logged by the data layer
(`WeatherRepository`) for **every** failed request to a weather service, in the foreground and the
background workers alike, including failures a fallback covered: Open-Meteo's reading failing before
OpenWeather's is used logs `open_meteo` / `current`, and air quality failing quietly logs
`open_meteo` / `air_quality`. A failure the screen shows is no longer logged a second time. City
search (geocoding), a name-only city with an empty name (no request is made) and an Open-Meteo
reply with no reading (OpenWeather's stands in) aren't counted, as on iOS. Read it as how reliable each service is, not how often people saw
an error.

| User property | Values | Meaning |
|---|---|---|
| `has_dog` | `yes`, `no` | Settings' "I have a dog" |
| `briefing_on` | `yes`, `no` | Morning briefings would actually arrive: the switch on, Remote Config has them on, and notifications are allowed |
| `walk_time_on` | `yes`, `no` | The same for walk nudges, plus a dog |
| `location_access` | `none`, `while_using`, `always` | Location access as allowed |
| `follow_location` | `yes`, `no` | Follow my location on and working: "Allow all the time" and a My Location to move |
| `units` | `metric`, `imperial` | The units actually used (Settings' choice, or the device's with "Use system setting") |
| `city_count` | `0`, `1`, `2-3`, `4+` | How many locations are saved |

User properties are set once the gates below have been applied at launch, again when *Share usage
statistics* is turned on, whenever a setting or the city list changes or Remote Config is
activated, and each time the app comes back to the foreground (to pick up permissions changed in
system settings).

### Gates

An event or user property is sent only if every gate passes:

1. **Remote Config kill switch** `analytics_enabled`: false drops every event, and turns Firebase
   Analytics collection off, on every install without an app update.
2. **The user's own opt-out**: Settings → About → *Share usage statistics* (on by default). It is
   enforced at the SDK level via `setAnalyticsCollectionEnabled`, at app start and whenever it
   changes, so Firebase's automatic events (`first_open`, sessions, screen views) stop too, not
   just ours. Flipping it is deliberately not itself tracked. An event logged in the first moments
   after launch, before the setting has been read (a notification tapped, say), waits for it.
3. **Firebase configured**: without `google-services.json` there is no Firebase app and nothing is
   sent.

Debug builds do send, but to their own `com.fangjet.weather.debug` app stream, so development
never pollutes the production numbers. Every analytics call is wrapped so it can never crash the
app; a failure just drops the event.

**No advertising ID.** The app shows no ads, so the manifest strips the `AD_ID` and
`ACCESS_ADSERVICES_*` permissions that `firebase-analytics` merges in, and turns off ad-ID
collection and ad-personalisation signals. Analytics keeps working on its app-instance ID.

Crashlytics is enabled in release builds only (off in debug).

The privacy policy is at [sunnyandmisty.com/privacy](https://sunnyandmisty.com/privacy), linked from
Settings → About → *Privacy Policy*, and the terms of use at
[sunnyandmisty.com/terms](https://sunnyandmisty.com/terms), linked from Settings → About → *Terms of Use*.

## Remote Config

Server-tunable values, so behaviour can change without shipping an update. The
app never blocks on a fetch: it starts from the in-app defaults in
[`remote_config_defaults.xml`](app/src/main/res/xml/remote_config_defaults.xml), reads the last
activated values on cold start, and refreshes in the background at most hourly. Values activated
while the app is open apply at once: the weather screen, Settings, onboarding and the update prompt
read Remote Config again on each activation. Every read is
validated: a missing or bad value falls back to the default rather than crashing.

| Key | Type | Default | What it does |
|---|---|---|---|
| `weather_refresh_interval_minutes` | number | `90` | Background weather refresh interval; values below the WorkManager minimum of 15 are raised to 15 |
| `radar_frame_interval_ms` | number | `850` | Delay between radar animation frames; outside 100–5000 falls back to 850 |
| `radar_enabled` | boolean | `true` | Radar kill switch: false hides the radar card (phone and tablet layouts) and skips the RainViewer timeline and tile requests, for when RainViewer or the OpenStreetMap tiles become unavailable |
| `walk_card_enabled` | boolean | `true` | Shows the "Best Walk Time" card; false hides it for everyone (phone and tablet layouts). Users can also turn it off in Settings |
| `hourly_forecast_enabled` | boolean | `true` | Shows the hourly strip; false hides it for everyone (phone and tablet layouts) |
| `next_rain_enabled` | boolean | `true` | Shows the "Rain starting around 3:15 PM" line from the 15-minute forecast; false hides it for everyone |
| `week_forecast_enabled` | boolean | `true` | Shows the rest of the week's day rows; false hides them for everyone (phone and tablet layouts) |
| `rain_outlook_enabled` | boolean | `true` | Shows the rain outlook card; false hides it for everyone, and the next-rain line shows as before |
| `rain_outlook_hours` | number | `10` | Hours the rain outlook charts, from the current one; whole number, valid 6–12 |
| `rain_outlook_min_chance` | number | `20` | The rain outlook only shows when some hour reaches this rain chance (%), which is also the chance from which an hour counts as wet ("Drying out after …"); whole number, valid 1–100 |
| `temperature_units_shown` | boolean | `false` | True shows the unit with temperatures ("89 °F"); false shows "89°" wherever a temperature carries its unit: the hero, week rows, day details, and the Feels Like and Paw Check tiles ("About 81°"). Temperatures already shown without one (the hero's high and low, the hourly strip, the walk card, notifications) stay as they are, and the units themselves don't change. See [Units](#units) |
| `open_meteo_enabled` | boolean | `true` | The current reading and forecasts for cities with coordinates come from Open-Meteo; false falls back to OpenWeatherMap's reading and 3-hourly forecast by lat/lon (foreground, background refresh, and notifications). To test the fallback on debug builds only, give it a false value for the "Android debug builds" condition (the debug build is its own Firebase app, `com.fangjet.weather.debug`); last done 11-17 to 11-19 |
| `air_quality_enabled` | boolean | `true` | Fetches hourly air quality after the Open-Meteo forecast (at most every 3 hours per city); false hides the Air quality tile and the walk planner ignores the air |
| `openweather_api_key` | string | `""` | Replacement OpenWeather API key, used from the next app start; empty uses the key built into the app. Lets a leaked key be rotated without an update. Not secret: Remote Config values reach every device |
| `open_meteo_api_key` | string | `""` | Replacement Open-Meteo API key (the commercial plan's), used from the next app start; empty uses the key built into the app. Lets a leaked key be rotated without an update. Not secret: Remote Config values reach every device |
| `android_min_supported_version` | string | `""` | Below this version (e.g. `1.1`) the app shows only "Time for an update" until it's updated. Empty never asks. iOS has its own key |
| `android_min_recommended_version` | string | `""` | Below this version a banner under the city tabs suggests updating; "Not now" hides it for a week. Empty never asks |
| `daily_weather_notifications_enabled` | boolean | `true` | The 8:30 AM morning briefing; false skips it (the morning run still plans the walk-time nudge) and hides its switch in Settings |
| `walk_time_notifications_enabled` | boolean | `true` | The Walk time nudge; false stops planning and posting it and hides its switch in Settings |
| `rain_notifications_enabled` | boolean | `false` | Rain alerts; false stops them and hides their switch in Settings (keeping the user's choice), and the Rain alerts channel isn't made. Off for the first release |
| `foreground_refresh_min_minutes` | number | `0` | Skips the silent refresh on returning to the foreground if that city's weather (or forecast, tracked separately) was fetched within this many minutes in this session; outside 0–1440 falls back to 0, which always refreshes. Pull-to-refresh, retry and switching cities are never throttled |
| `walk_hot_pavement_c` | number | `46` | Pavement °C (46 is about 115 °F) at or above which the walk rating is *Paws hot* and that hour is not walkable; valid 40–70 |
| `walk_warm_pavement_c` | number | `40` | Pavement °C at or above which the Today Paw Check tile says *Getting hot* and that hour is not suggested for a walk (a walk now rates *Okay*); valid 30–65, and below `walk_hot_pavement_c` (otherwise 7 below it) |
| `walk_dangerous_pavement_c` | number | `57.2` | Pavement °C (57.2 is 135 °F) at or above which the Today Paw Check tile says *Dangerously hot*; valid 45–80, and above `walk_hot_pavement_c` (otherwise 5 above it) |
| `walk_icy_pavement_c` | number | `0` | Pavement °C below which the Today Paw Check tile says *Icy, watch for salt* after rain or snow in the last 12 hours or with snow on the ground, and *Below freezing* otherwise; valid -20–10 |
| `walk_max_rain_chance` | number | `30` | An hour is walkable only below this rain chance (%), compared with the chance as shown (nearest 10%, nothing under 10%); whole number, valid 0–100 |
| `walk_comfort_min_c` | number | `3` | Coldest comfortable walking temperature (°C, feels-like); valid -20–20, and below `walk_comfort_max_c` |
| `walk_comfort_max_c` | number | `27` | Warmest comfortable walking temperature (°C, feels-like); valid 15–40, and above `walk_comfort_min_c` |
| `walk_hours_start` | number | `7` | First local hour a walk may be suggested (inclusive); whole number, valid 0–23, and before `walk_hours_end` |
| `walk_hours_end` | number | `20` | Last local hour a walk may be suggested (inclusive); whole number, valid 0–23, and after `walk_hours_start` |
| `pet_hot_threshold_c` | number | `30` | At or above this °C (feels-like) the pets look hot and the walk rating is *Paws hot*; valid 20–45, and above `pet_cold_threshold_c` |
| `pet_cold_threshold_c` | number | `0` | At or below this °C (feels-like) the pets look cold and the walk rating is *Too cold*; valid -20–10, and below `pet_hot_threshold_c` |
| `walk_bad_air_band` | number | `3` | Air quality band (0 good to 5 worst) from which a walk is potty breaks only: hours aren't suggested, the walk card and hero say why, and the Air Quality tile says "Potty breaks only today". 3 is US "Unhealthy" and Europe's "Poor"; the worst band (5) keeps pets inside whatever this is; valid 1–5 |
| `analytics_enabled` | boolean | `true` | Analytics kill switch; see [Gates](#gates) |
| `tile_feels_like_enabled`, `tile_wind_enabled`, `tile_humidity_enabled`, `tile_paw_check_enabled`, `tile_daylight_enabled`, `tile_sky_enabled` | boolean | `true` | One switch per Today tile (`tile_sky_enabled` is Misty's View, the sky and visibility tile); false hides that tile for everyone |
| `tile_uv_enabled` | boolean | `false` | The UV index tile; while off, UV stays in the Daylight tile's header (it still gets its own tile when there's no Daylight tile) |
| `seasonal_themes_enabled` | boolean | `true` | Seasonal themes (Halloween, Thanksgiving); false switches them all off |
| `seasonal_themes` | string | the built-in list | The themes as a JSON list (format: `SeasonalTheme`), replacing the list built into the apps (the shared rules' `SeasonalThemes.BUILT_IN_JSON`) when valid; empty keeps it. A new theme for a fixed date, a date range or an nth weekday needs no app update |
| `review_prompt_enabled` | boolean | `false` | The ratings prompt: true lets the app ask for Play's review sheet at a happy moment, by the rules in the other `review_prompt_` keys. Off for the first release |
| `review_prompt_min_days_installed` | number | `7` | Calendar days since install before asking (never on the day of install); whole number, valid 1–365 |
| `review_prompt_min_active_days` | number | `5` | Different days the weather screen was shown before asking; whole number, valid 1–100 |
| `review_prompt_moments` | string | `great_walk,pleasant_weather` | The moments that can ask, comma-separated: `great_walk` (the walk card says now is a great time) and `pleasant_weather` (the pets sunny or fair by day). Unknown names are ignored; empty never asks |
| `review_prompt_delay_seconds` | number | `3` | Seconds the moment must stay on screen, unchanged, before asking; whole number, valid 0–30 |
| `review_prompt_once_per_version` | boolean | `true` | Asks at most once per app version |
| `review_prompt_cooldown_days` | number | `120` | Calendar days between asks; whole number, valid 30–365 |
| `review_prompt_max_requests` | number | `3` | Asks in all, ever; 0 means no limit; whole number, valid 0–20 |
| `review_prompt_on_notification_open` | boolean | `false` | True lets a visit that started from a tapped notification ask; false leaves those visits alone |

The website's paw safety page (sunnyandmisty.com/paw-safety, `paw-safety/index.html` in
tuckercr/sunny-misty-web) lists Paw Check's bands at the defaults of `walk_warm_pavement_c`,
`walk_hot_pavement_c`, `walk_dangerous_pavement_c` and `walk_icy_pavement_c`. When one of those
defaults changes, update that page in °C and °F and deploy the site.

The walk and pet-mood thresholds are always Celsius, whatever units the user picks. A value outside
its valid range (or a fractional value for a whole-number key) falls back to its default, and so
does any pair that isn't strictly ordered (comfort min/max, walk hours start/end, pet cold/hot):
both values of the pair revert together. Validation lives in
[`PetWeatherThresholds`](app/src/main/java/com/fangjet/weather/domain/PetWeatherThresholds.kt).

[`firebase/remoteconfig.template.json`](firebase/remoteconfig.template.json) is the source of truth
for the console parameters; keep it, `remote_config_defaults.xml`, and
[`RemoteConfigRepository`](app/src/main/java/com/fangjet/weather/data/RemoteConfigRepository.kt)
in step.

## Firebase setup

The app is wired to the Firebase project **`cats-dogs-weather`** (Analytics, Remote Config,
Crashlytics). To build against it, or your own:

1. Create a project at [console.firebase.google.com](https://console.firebase.google.com) **with
   Google Analytics enabled**, as events silently no-op if the project has no linked Analytics
   property.
2. Register **two** Android apps under it: `com.fangjet.weather` and `com.fangjet.weather.debug`.
   Debug builds use an `applicationIdSuffix`, and the `google-services` plugin matches package
   names exactly.
3. Download the merged `google-services.json` to `app/`. It is git-ignored; each developer
   supplies their own. CI restores it from the base64-encoded `GOOGLE_SERVICES_JSON` Actions secret
   when that is set, and builds without Firebase when it isn't.
4. Deploy the Remote Config parameters from this repo (the default project is set in
   [`.firebaserc`](.firebaserc)):
   ```bash
   firebase deploy --only remoteconfig
   ```
   `firebase remoteconfig:get` shows what is live. See [`firebase/README.md`](firebase/README.md).
5. In Analytics settings, set data retention to **14 months**.

## Unit tests

JVM unit tests (JUnit 4, MockK, and `kotlinx-coroutines-test`) live in `weather-api/src/test` and
`app/src/test`; `./gradlew test` runs both. The rules' own tests (walk advice, walk checks, moods,
themes, thresholds, stale readings, next rain, the rain outlook and today's tiles) are in the shared
module, where they run on the JVM and iOS; the tests here cover how this app words and shows them.

| Module | Test class | What it covers |
|---|---|---|
| `:weather-api` | `ForecastAggregatorTest` | Noon-slot selection, grouping by the city's local days (not UTC), daily min/max and rain chance, chronological hourly slots |
| `:weather-api` | `OpenMeteoForecastSourceTest` | Open-Meteo mapping: drops past hours, city-timezone grouping and labels (half-hour offsets, DST), weather codes, UV, pavement heat, each hour's rain amount |
| `:weather-api` | `HourlySlotTest` | A forecast cached before hourly rain amounts still decodes, and the amount is cached |
| `:weather-api` | `AirQualityRequestTest` | Air quality asks only for the city's scale (both without a time zone), parses one scale's fields, leaves the forecast standing when it fails, and is reused for 3 hours on the same scale while it covers the next 24 hours |
| `:weather-api` | `WeatherHelpersTest` | WMO weather-code mapping to conditions and day/night icons; pavement-heat estimate |
| `:weather-api` | `OpenWeatherParsingTest` | Kotlinx Serialization parsing of OpenWeatherMap current-weather and forecast payloads, including the UTC offset |
| `:weather-api` | `GeocodingDirectParsingTest` | Geocoding payload parsing when `state` is omitted |
| `:weather-api` | `GeocodingRepositoryTest` | City search: input trimming, label formatting (and the name, rest of the label and short label Add location shows), short-query and missing-key short-circuits, failure wrapping |
| `:weather-api` | `WeatherRepositoryTest` | Repository contract: coordinate routing (incl. `open_meteo_enabled` on/off and a failing `ForecastSourcePolicy`), Open-Meteo's reading with OpenWeather as the backup, My Location's name, city-query trimming, error mapping |
| `:weather-api` | `WeatherFailureReportingTest` | Every failed weather request reported with its provider and request (`weather_error`), including ones a fallback covered and air quality failing quietly; nothing when all work; a failing reporter never breaks a fetch |
| `:weather-api` | `OpenMeteoCurrentTest` | Open-Meteo's current reading mapped for the hero, today's range holding the reading |
| `:weather-api` | `RadarRepositoryTest` | RainViewer timeline parsing, past/nowcast frame ordering, and radar and coverage tile URLs |
| `:weather-api` | `CurrentWeatherTest` | UTC-offset handling, including caches written before the offset existed |
| `:weather-api` | `WeatherUnitsTest` | Celsius conversion and locale-to-unit mapping (US and territories imperial, others metric) |
| `:app` | `WeatherForecastViewModelTest` | Cache-first loading, refresh races, background-refresh staleness guards, the `foreground_refresh_min_minutes` throttle, `walk_card_enabled`, the section switches, `temperature_units_shown`, and Remote Config pet thresholds |
| `:app` | `RadarViewModelTest` | Stale-timeline refresh (10 minutes, measured from the request), keeping the old timeline on a failed refresh, the coverage layer loaded once per city and tile host, and `radar_enabled` gating |
| `:app` | `RadarCoverageTest` | Whether the city has radar from its pixel in RainViewer's coverage layer, and where that pixel is |
| `:app` | `SettingsViewModelTest` | Unit-override selection, *Share usage statistics*, the walk card setting, cache clearing, and `permission_changed` for Follow my location and the trips to the app's settings |
| `:app` | `AnalyticsRepositoryTest` | Analytics gates: kill switch, user opt-out, both on, an event waiting for the opt-out to load, and never crashing; every event's parameters and every fixed value matching iOS; onboarding's permission results |
| `:app` | `AnalyticsUserPropertiesTest` | The user properties' values (briefings and walk nudges only when they'd arrive, location access, following, units, city count bands), and when they're set |
| `:app` | `AnalyticsCollectionControllerTest` | SDK collection flag follows the opt-out and kill switch, at start and on change |
| `:app` | `PetWeatherThresholdsTest` | Remote Config threshold validation: ranges, non-finite values, and pair ordering fallbacks |
| `:app` | `ReviewPromptTest` | The ratings prompt's rule (days installed and active by the calendar, moments, interruptions and notification visits, once per version, cooldown, limit), its Remote Config validation, which weather screens are a happy moment, and the view model's delay, day counting and visits; the same cases as iOS |
| `:app` | `PetMoodTest` | Pet mood selection by conditions, temperature, and night, with configurable hot/cold cut-offs; night captions by the city's local hour; fog, mist and haze as fog, never a mood |
| `:app` | `HeroCaptionTest` | The cloudy mood's partly cloudy and fog captions (with and without a dog), their walk suggestions left out when now isn't the time, cold fog and a foggy night keeping their own captions, and no nap caption before noon city time |
| `:app` | `WalkAdvisorTest` | Walk rating and best time: rain, comfort range, walking hours, daylight, raining now, pavement heat, imperial input, "tomorrow" in the city's calendar, 24-hour cap |
| `:app` | `WalkCheckTest` | The walk verdict's levels for wind (near gale to hurricane force), air (by `walk_bad_air_band`), pavement, heat, cold, storms, rain and the dark; the order of reasons; pollutant names; the walk card's captions and danger rating; hurricane and storm warnings ahead; the hero's reason captions and leaving out walk captions; the Air Quality tile following the walk rules |
| `:app` | `HeroSmokeTest` | When the hero is smoky: haze for smoke at potty breaks only, ash at the worst band, not for a caveat, dust or ozone, smoke found behind a worse reason, and OpenWeather's Smoke and Ash; the same cases as iOS |
| `:app` | `MoonPhaseTest` | The moon's phase from the date, checked against published phases |
| `:app` | `WeatherIconTest` | Icon for each condition by day and night, moon phases, and southern-hemisphere mirroring |
| `:app` | `CalmWindTest` | Calm wind reads as 0, and visibility at the 10 km cap reads as clear |
| `:app` | `DevicePlaceNamesTest` | My Location's name kept until it moves 1 km, failed lookups tried again |
| `:app` | `TemperatureTextTest` | Temperatures with and without their unit (`temperature_units_shown`): both unit systems, negatives, the same whole degrees either way, and inside "About …" and "Dew point …" |
| `:app` | `DistanceUnitsTest` | Visibility in miles or km: the unit choice, or the measurement system for "System default" |
| `:app` | `AppConfigModuleTest` | The OpenWeather key: a Remote Config replacement wins over the built-in key |
| `:app` | `CurrentSlotsTest` | `fromCurrentSlot`: drops past hourly and 3-hourly slots, keeps the one in progress |
| `:app` | `RainOutlookTest` | When the rain outlook shows (minimum chance, switch, window size), its headline (now or around, likely or a chance, the next-rain line's words), drying out, the total in mm or inches, and the bars at the chance the strip shows |
| `:app` | `LocaleWeatherUnitsTest` | An explicit Celsius/Fahrenheit system preference beats the locale; unknown falls back to it |
| `:app` | `WelcomeViewModelTest` | Onboarding state and persistence, `onboarding_step` once per step, and `onboarding_complete`'s answers |
| `:app` | `CityRepositoryTest` | Add, remove, reorder, active-city tracking, legacy single-city migration, and `city_added` firing with how it was added |
| `:app` | `GeoLocationViewModelTest` | City autocomplete: short input, latest search wins, a failed search told apart from finding nothing |
| `:app` | `AddLocationRulesTest` | Add location's button: the first row named what was typed (accents ignored), the size check that stops "Nas" adding Nås, saved places (label or within 2 km, never My Location) gone to, and failed or empty searches |
| `:app` | `LocationPermissionViewModelTest` | Current-location lookup: permission denial, cached vs current location, failure, `LocationRepository`'s position reads, and permission answers: asking again after "Ask every time", an instant refusal opening the app's settings and the return from them, slow refusals, grants forgetting refusals, and `permission_changed` for Add My Location |
| `:app` | `WeatherScreenStepsTest` | The weather screen's refreshes and My Location steps |
| `:app` | `NotificationWorkerLogicTest` | Briefing text (with hurricane and storm warnings), walk-time planning and nudge, rain alerts (lead, quiet hours, once per shower), city-timezone "today" matching, and the switches |
| `:app` | `UpdateWorkerLogicTest` | Background refresh result routing, caching, resolved units, and skipping a city fetched in the last 30 minutes |

Compose UI tests live in `app/src/androidTest` and run on an emulator in CI via a separate
`instrumented-tests` job:

| Test class | What it covers |
|---|---|
| `WelcomeScreenTest` | Welcome copy and the *Get started* callback |
| `OnboardingNotificationScreenTest` | Notification onboarding copy, both buttons, and *Not now* |
| `CurrentWeatherScreenTest` | Current-weather screen states: empty, error with retry, forecast error, upcoming day, hourly strip and rain chance, the rain outlook shown for a wet hour and hidden when `rain_outlook_enabled` is off, radar shown by default and hidden when `radar_enabled` is off |
| `LocationsScreenTest` | Manage Locations: tapping a row makes it active, Move up / Move down accessibility actions, delete buttons name their city |
| `AddLocationScreenTest` | Add location: the button names what it adds and the Search key does the same, tapping a row adds it, a far smaller match asks for a pick, a saved place is marked and gone to, and the X closes it |

## Text and translations

The app's own words, on screen and in notifications, live in `app/src/main/res/values/strings.xml`
(captions with several variants are `<string-array>`s there), in British English, word for word the
same as iOS. The exceptions are at the end of this section.

- Compose screens read it with `stringResource`. Rules that pick what to say, such as the walk card
  and the hero captions, return a resource id and its arguments (`WalkText`) instead of text, so they
  stay plain JVM code.
- Notifications are written by `worker/NotificationWorkerLogic.kt` through `util/Strings`: the
  workers pass `context.resources.asStrings()`, and the unit tests pass `StringsXml`, which reads
  strings.xml itself, so they check the real English wording without Robolectric.
- Each sentence is one string with numbered arguments (`%1$d° and %2$s in %3$s`), so a translation
  can reorder them. Code joins whole sentences, never pieces of one. Use `<plurals>` for anything that
  counts, and `translatable="false"` only for text that isn't language (URLs).

To add a language, add `app/src/main/res/values-<code>/strings.xml` (`values-fr`, `values-de`)
with the translated strings under the same names, keeping every `%1$s`-style argument and
escaping apostrophes (`\'`). Anything left out falls back to English; `./gradlew lint` lists what's
missing. For the language to show in Android 13's per-app language settings, also turn on
`androidResources { generateLocaleConfig = true }` with an `app/src/main/res/resources.properties`
naming the default (`unqualifiedResLocale=en-GB`). Some text isn't in strings.xml yet: weather
descriptions ("light rain") come from the API layer (`weather-api`'s `WmoWeatherCodes.kt`, and
OpenWeather in English), seasonal theme captions come from the built-in themes or Remote Config,
and times and dates use fixed 12-hour patterns ("3:15 PM", "Mon, Jan 1").

## Units

Users choose their preferred units in Settings: **System default**, **Celsius (°C)** (metric), or
**Fahrenheit (°F)** (imperial). When set to System default, the app reads the Android 14+ temperature
preference where available, and otherwise falls back to a locale-based heuristic (the US and its
territories to Fahrenheit, otherwise Metric).

Temperatures are whole degrees with just the degree sign ("89°", "About 81°"), as other weather
apps show them. With Remote Config `temperature_units_shown` on they carry their unit ("89 °F",
"-3 °C"), with the same number and units; `formatTemperature` is the one place that decides. The hero's high and low, the
hourly strip, the walk card and notifications never carry the unit.

Visibility follows the same choice: km for Celsius, miles for Fahrenheit. For System default it
follows the system's measurement system, where the US and UK use miles (Android 9+; earlier
versions use the same locale heuristic).

## Accessibility

- TalkBack labels on every control. Settings' unit choices are single radio items, the radar slider
  reads as the frame's time, and Manage Locations rows offer Move up and Move down actions in place
  of dragging.
- Touch targets of at least 48 dp.
- Text meets WCAG AA contrast: the light theme's primary is `#01579B`, and in dark mode the paw and
  icons keep their contrast against the cards.
- Layouts reflow at the largest font sizes.

## Author

Built by [Colin Tucker](https://fangjet.com), a senior Android engineer. More projects at [fangjet.com/projects](https://fangjet.com/projects).
