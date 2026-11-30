# How Weather works

A plain-language guide to the app: what each part does and where it lives in the code. No
programming knowledge needed. File paths are inside `app/src/main/java/app/forecast/weather/`.

## The big picture

When the app opens it finds the phone's position, then asks several public services for the
forecast there. The National Weather Service comes first, since its answer names the city and the
forecast grid that the other lookups need. The rest run side by side: alerts, the nearest weather
station's current conditions, UV from the EPA, air quality from AirNow, and a county name from the
Census Bureau when no city is given. The results are combined into one forecast and shown.

The app keeps nothing on the phone. The last forecast stays in memory while the app is open, so
rotating the phone doesn't reload it. Each refresh asks the services again.

## Screens and their files

| Screen | What it shows | File |
| --- | --- | --- |
| Start | Asks for location once, then loads the forecast | `MainActivity.kt` |
| Forecast | The whole page: place, temperature, alerts, the 24-hour strip, the 10-day list, detail cards and notes | `ui/WeatherScreen.kt` |
| Messages | Loading, the location request, and errors, each with one button | `ui/WeatherScreen.kt` |
| Cards and icons | The rounded cards, section headings and the icon for each sky | `ui/components/Cards.kt` |

## Where the data comes from

| Information | Service | File |
| --- | --- | --- |
| Forecast for the next 10 days, the grid, the city and state | National Weather Service | `data/NwsApi.kt` |
| Current temperature, humidity, wind, pressure and visibility | Nearest National Weather Service station | `data/NwsApi.kt` |
| Active warnings and watches | National Weather Service | `data/NwsApi.kt` |
| Today's UV index peak | EPA, by city and state | `data/EpaUvApi.kt` |
| Current air quality | EPA AirNow (needs a key) | `data/AirNowApi.kt` |
| County name | U.S. Census Bureau | `data/CensusApi.kt` |
| The phone's position | The phone's own location manager | `data/DeviceLocation.kt` |

The services are called through one shared helper, which identifies the app to them and retries
once if a service asks it to slow down: `data/Http.kt`. The order of the calls and what happens
when one fails is in `data/WeatherRepository.kt`: a failed supporting service adds a note on the
screen, and only a failed basic forecast stops the page from loading.

## Turning words into pictures and categories

The weather services describe the sky in words, such as "Mostly Cloudy" or "Chance Showers". The
app reads those words to choose an icon and to decide between day and night styling:
`data/WeatherKinds.kt`. The same file holds the air-quality and UV bands and the compass points for
wind direction.

## Permissions

| Permission | Why |
| --- | --- |
| Internet | Fetching the forecasts |
| Coarse and fine location | Finding the phone's position for the forecast |

The app doesn't store the position. It is used to ask for the forecast and then dropped.

## Settings

The app has no settings screen yet. The AirNow key is set on the computer that builds the app
(see README.md), not in the app.
