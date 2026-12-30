# How Weather works

A plain-language guide to the app: what each part does and where it lives in the code. No
programming knowledge needed. File paths are inside `app/src/main/java/app/forecast/weather/`.

## The big picture

When the app opens it finds the phone's position, then asks several public services for the
forecast there. The National Weather Service comes first, since its answer names the city and the
forecast grid that the other lookups need. The rest run side by side: alerts, the nearest weather
station's current conditions, UV from the EPA, air quality from AirNow, and a county name from the
Census Bureau when no city is given. The results are combined into one forecast and shown.

The app keeps its settings, the place you searched for, and the last forecast it loaded on the phone.
The forecast is saved to a file in the app's private storage, so the app shows it straight away when
it opens, and a background refresh replaces it. The background refresh runs through WorkManager
about once an hour (Settings can change this). It uses the searched place. Without one, it reads the
phone's current location each time and saves it; when background location isn't allowed (it's off unless
you allow it in Settings), it uses the last saved location. A refresh that fails for a passing reason is
tried again up to three times, then waits for the next one. Opening the app loads a new forecast only when
the one on screen is more than 15 minutes old or may be for somewhere else. When you search for a
place, the forecast follows that place rather than your location until you choose your own location
again, with the location button on the forecast or in Settings. The searched place is forgotten only
once the forecast for your location has loaded.

## Screens and their files

| Screen | What it shows | File |
| --- | --- | --- |
| Start | Asks for location once, then loads the forecast, and switches between the three screens | `MainActivity.kt` |
| Forecast | The top bar with search and Settings, then the place, temperature, alerts, the 24-hour strip, the daily list (seven days, or six when the last night has no forecast), detail cards and notes. Pulling down from the top, or tapping the refresh button, reloads the forecast; the refresh arrow spins while any load runs, and a second refresh can't start while one is running. The location button beside it loads the forecast for where the phone is, asking for the location permission if it's missing; its icon has a filled centre while the forecast follows the phone and an empty one for a searched place. When a refresh fails with a forecast already on screen, the forecast stays and a short note at the bottom says it couldn't refresh | `ui/WeatherScreen.kt`, `ui/WeatherViewModel.kt` |
| Search | A text box for a street address, and the matching places to pick from | `ui/SearchScreen.kt` |
| Settings | Units, the place the forecast follows, the data sources and the version | `ui/SettingsScreen.kt` |
| Top bar parts | The search pill and the back-arrow bar used by the other screens | `ui/components/TopBars.kt` |
| Messages | Loading, the location request, and errors, each with one button | `ui/WeatherScreen.kt` |
| Status bar icons | Dark or light clock and icons at the top of every screen, so they can be read: they follow the sky on the forecast and the phone's theme everywhere else | `ui/components/StatusBarIcons.kt` |
| Cards and icons | The rounded cards, section headings and the icon for each sky | `ui/components/Cards.kt` |
| Saved settings | The units and the searched place, kept in the app's private preferences | `data/Prefs.kt` |
| Saved forecast | The last forecast, written to a file so it shows on opening and can be read by widgets later | `data/ForecastStore.kt`, `data/ForecastJson.kt` |
| Home-screen widgets | Six widgets read the saved forecast: temperature (1×1 up to 1×2), current conditions (5×1), five-day (5×2), hourly (5×1), rain and UV (2×1), sun and moon (2×1). They redraw after each refresh and setting change. Each has its own name and preview in the widget picker. Text is measured with the phone's font and font size, and shrinks when it would otherwise run past the widget's edge. Long conditions are always reworded to be shorter, the same on every phone; the forecast screen keeps the weather service's wording. Tapping a widget opens the app | `widget/Widgets.kt`, `widget/WidgetFit.kt`, `widget/WidgetRefresh.kt`, `res/xml/widget_*.xml` |
| Quick Settings tile | A tile showing the current conditions as a white icon, with the feels-like temperature as its subtitle. It uses the same shorter wording as the widgets. Tapping it opens the app. It redraws with the widgets | `widget/WeatherTileService.kt`, `widget/WidgetFit.kt`, `widget/WidgetRefresh.kt`, `AndroidManifest.xml` |
| Widget background and icons | Settings chooses a card or a transparent background for all widgets, and colour or white weather icons | `ui/SettingsScreen.kt`, `data/Prefs.kt`, `widget/Widgets.kt` |
| Weather icons | Colour icons in the app icon's style, plus one-colour versions for the Quick Settings tile and for widgets set to white icons: vector drawables in `res/drawable/weather_*.xml`, drawn by `scripts/weather-icons.py`. To change or add one, edit the script and run it from the repo root | `ui/components/WeatherIcon.kt`, `widget/WeatherTileService.kt`, `scripts/weather-icons.py` |
| App icon | An adaptive icon: an orange-to-blue fade behind a sun, a rain cloud and wind, plus a one-colour version for themed icons. The artwork sits inside the safe circle so every launcher shape shows all of it | `res/mipmap-anydpi/ic_launcher.xml`, `res/drawable/ic_launcher_background.xml`, `res/drawable-nodpi/ic_launcher_*.png` |
| Detail sheet | The bottom sheet shown when an alert, an hour or a day is tapped. A day's sheet includes the weather service's full wording and the wind for the day and night. An hour's sheet adds its feels-like temperature, cloud cover, humidity, dew point, wind direction and gusts | `ui/components/DetailSheet.kt` |
| Detail pages | Full-screen pages for temperature (opened by tapping the big temperature), wind, air quality, visibility, the sun, the moon, UV, humidity, pressure and precipitation, opened from their cards | `ui/DetailPages.kt` |
| Trend chart and scales | The labelled line chart on the detail pages, with its points spaced by time, and the scale tables | `ui/components/TrendChart.kt` |
| Precipitation | Rain and snow for the next 24 hours, from the National Weather Service grid data | `data/NwsApi.kt`, `ui/WeatherScreen.kt` |
| Pressure trend and rain timing | Which way the station's pressure moved over the last three hours and the weather that tends to follow, on the pressure card and page; and a line on when rain is likely in the next 24 hours, on the precipitation card and page | `data/Outlook.kt` |
| Sun and moon | Sunrise, sunset, first and last light, the golden hour, solar noon and how high the sun gets, day length and how it changed since the day before, the moon's phase, and the dates of the next full and new moon, worked out on the phone from the place and date, on separate sun and moon pages. Sunrise and sunset also decide whether each forecast hour shows the sun or the moon, since the weather service marks day and night on a fixed clock | `data/Astronomy.kt`, `data/NwsApi.kt` |
| Background refresh | Refreshes the saved forecast on a schedule (hourly by default) through WorkManager. The widgets are also redrawn each hour from the saved forecast, so they keep up when it refreshes less often or the phone is offline | `data/ForecastRefresh.kt`, `data/RefreshWorker.kt`, `widget/WidgetRefresh.kt` |
| Dropping what's over | A saved forecast can be hours old, so the screen and the widgets leave out hours and days that have passed, alerts that have ended, and yesterday's high, low, UV and air quality. Once the forecast is more than three hours old, this hour's forecast stands in for the station's reading | `data/Models.kt` |
| Times | Every time shown is the one on a clock at the forecast's place, not the phone's. The place's time zone comes from the weather service, and is named beside a time when it differs from the phone's | `data/PlaceTime.kt`, `data/NwsApi.kt` |
| Answers kept between refreshes | The place's forecast grid and nearest stations (for a day) and the day's UV peak, so each refresh asks for less | `data/PlaceCache.kt` |
| Sky behind the forecast | The animated sky behind the whole forecast screen, by sky type and day or night: each sky type has its own colours and motif, such as racing clouds and wind streaks for windy, ice pellets for sleet, hailstones and lightning for hail, and warm bands for haze. It's drawn only as often as its motion needs, and rests while a details sheet is open. Cards are see-through over it. Whether it's day or night is worked out once for the sky, the text on it and the "Now" hour, and checked again whenever the app comes back to the screen and once a minute while it's open, so it turns to night at sunset like the wallpaper. Coming back to the app also shows any newer forecast the background refresh saved | `ui/components/WeatherBackdrop.kt`, `data/Backdrop.kt` |
| Live wallpaper | A still picture of the saved sky for the home screen, the same skies as the forecast screen, checked every ten minutes and repainted when the sky has changed. Set from Settings | `wallpaper/ForecastWallpaperService.kt`, `res/xml/forecast_wallpaper.xml` |

## Where the data comes from

| Information | Service | File |
| --- | --- | --- |
| Forecast for the next 7 days with its full day and night wording, the grid, the city and state | National Weather Service | `data/NwsApi.kt` |
| Rain, snow and ice totals, the low, sky and chance of rain for nights the period list doesn't reach, and each hour's wind gusts, feels-like temperature, cloud cover, chance of thunder and visibility | National Weather Service grid data, downloaded once per refresh | `data/NwsApi.kt`, `data/WeatherRepository.kt` |
| Current temperature, condition, humidity, dew point, wind, gusts, pressure and visibility | Nearest National Weather Service station. A station with no recent temperature is passed over for the next nearest. When there's still no temperature or condition, it comes from this hour's forecast | `data/NwsApi.kt`, `data/WeatherRepository.kt` |
| Visibility, humidity, pressure and temperature for the last 24 hours, and rain in the last 1, 3 and 6 hours | Nearest National Weather Service station | `data/NwsApi.kt` |
| Active warnings and watches, with how urgent and how certain they are, what to do, the areas covered, and when they start and end | National Weather Service | `data/NwsApi.kt` |
| Today's UV index peak | EPA, by city and state. An answer for another day is left out | `data/EpaUvApi.kt` |
| Air quality forecast | EPA AirNow forecast for the area today, through the weather relay, which holds the AirNow key | `data/AirNowApi.kt` |
| County name and address search | U.S. Census Bureau geocoder | `data/CensusApi.kt` |
| The phone's position | The phone's own location manager. A position that's only minutes old is used again | `data/DeviceLocation.kt` |

Units are applied only when text is made for the screen, so the services' own units (°F, mph,
inches, miles) are kept as they arrive: `data/Units.kt`.

The services are called through one shared helper, which identifies the app to them and retries
once if a service asks it to slow down: `data/Http.kt`. The order of the calls and what happens
when one fails is in `data/WeatherRepository.kt`: a failed supporting service adds a note on the
screen, and only a failed basic forecast stops the page from loading.

## Turning words into pictures and categories

The weather services describe the sky in words, such as "Mostly Cloudy" or "Chance Showers". The
app reads those words to choose an icon and to decide between day and night styling:
`data/WeatherKinds.kt`. The most significant weather in the words wins: storms, then hail, freezing
rain, sleet, rain and snow together, snow, drizzle, rain, fog and haze, and only then the amount of
cloud. Rain or snow that comes and goes ("Showers", "Chance Rain") is drawn with the sun or moon
showing between, and a dry sky shows the windy icon when the words say windy or the wind reaches
25 mph. The same file holds the air-quality and UV bands and the compass points for
wind direction.

## Permissions

| Permission | Why |
| --- | --- |
| Internet | Fetching the forecasts |
| Coarse and fine location | Finding the phone's position for the forecast |
| Background location (optional) | Refreshing the forecast from where you are while the app is closed. Allowed from Settings |

The position is used to ask for the forecast. For air quality, it goes to the weather relay rounded to about 11 km. The app keeps the phone's last known location for the background refresh, at full precision. It's left out of Android's backups.

## Settings

Settings are in the Settings screen, opened from the button beside the search bar. They are the
units and the choice of place (a searched place, or your own location). The app carries no AirNow key:
air quality goes through the weather relay, whose address is set when the app is built (see
README.md).

## Dev builds

Debug builds install as a separate app, "Weather Dev" (`app.forecast.weather.dev`), so a build from a
branch can be tried beside the official app. They keep their own settings, saved forecast, widgets
and tile. They're signed with a throwaway key kept in the repository (`app/dev.keystore`), so each
dev build updates the last one; releases are signed with the private release key instead. The names
dev builds show are in `app/src/debug/res/values/strings.xml`, and the setup is in
`app/build.gradle.kts`.

## Zapstore and the store pictures

Releases are published on Zapstore, the Nostr app store, by hand from the Actions tab with the
**Zapstore publish** workflow (`.github/workflows/zapstore-publish.yml`). The listing is
`zapstore.yaml`. `.github/zapstore/ci_proof_signer.go` is the one file added to Zapstore's
publishing tool, `.github/zapstore/zsp-signer.patch` keeps a relay that is down from blocking the
request to the signer, and **Zapstore claim** (`zapstore-claim.yml`) only proves the app is the owner's.

The **Screenshots** workflow (`screenshots.yml`, `scripts/screenshots.sh`) opens a dev build on an
emulator placed in Denver, with that day's real forecast, and pushes pictures of its screens to the
`screenshots` branch. The chosen ones are kept in `fastlane/metadata/android/en-US/images/phoneScreenshots/`
for the README and the Zapstore listing.
