# Weather

A forecast app for Android 16 and later, for the United States. It shows the forecast for where
the phone is, in the style of the stock Pixel weather app: a large temperature, the next 24 hours,
a 10-day range list, and cards for UV, air quality, wind, humidity, visibility and pressure.

- **Official sources.** Forecasts, observations and alerts come from the National Weather
  Service. UV comes from the EPA, air quality from the EPA's AirNow service, and county names from
  the U.S. Census Bureau.
- **No accounts.** Nothing to sign up for. Only AirNow needs a key, and that key stays on your own
  computer or in CI.
- **Nothing stored.** The app keeps the last forecast in memory while it runs. Your position is
  used to ask for the forecast and is not saved or sent anywhere else.
- **Modern look.** Jetpack Compose and Material 3 Expressive, wallpaper colours and Google Sans
  Flex, shared with [Calendar](https://github.com/jawsh207/Calendar).

## Using it

On first launch the app asks for location. Without it the app can't know where to forecast, so
it shows a button to allow it. Pull the refresh button at the top to reload the forecast.

- **Top:** the place (city and state from the weather service, or the county if the service
  doesn't name a city) and when the forecast was last updated.
- **Alerts:** any active warning or watch for the place, shown in red above the forecast.
- **Next 24 hours:** each hour's sky, temperature and chance of rain, scrolling sideways.
- **10-day forecast:** each day's sky, chance of rain, low and high. The bar shows where that
  day's range sits across the week.
- **Detail cards:** today's UV peak, the current air quality, wind, humidity, visibility and
  pressure.
- **Notes:** anything that couldn't be loaded, such as air quality without a key, is listed here
  rather than leaving an empty card.

## Data sources and terms

| Service | Used for | Key |
| --- | --- | --- |
| National Weather Service (api.weather.gov) | Forecasts, current conditions, alerts, city and state name | None; the app identifies itself with a User-Agent header |
| EPA Envirofacts (data.epa.gov) | Today's UV index peak, by city and state | None |
| EPA AirNow (airnowapi.org) | Current air quality | Required; see below |
| U.S. Census Bureau geocoder | County name when no city is given | None |

The app uses only the current conditions. It doesn't store the data it receives.

## Building

Install JDK 21 and the Android SDK (Android 16 platform). Then:

```sh
./gradlew :app:testDebugUnitTest   # unit tests
./gradlew :app:assembleDebug       # debug APK in app/build/outputs/apk/debug/
```

### The AirNow key

Get a key from AirNow and put it in `local.properties` in the project root. That file is
gitignored, so the key stays out of the repository:

```properties
airnow.key=YOUR_KEY_HERE
```

The key is compiled into the APK. Don't share the APK if you want the key kept private. Without a
key the app still works; the air-quality card explains that a key is needed.

For CI, add the key as a repository secret named `AIRNOW_API_KEY` (Settings → Secrets and
variables → Actions). The build reads it from the environment.

## Permissions

| Permission | Why |
| --- | --- |
| Internet | Fetching the forecasts from the services above |
| Coarse and fine location | Finding the phone's position for the forecast |

## Documentation

For what each part of the app does and which file it lives in, see
[docs/HOW-IT-WORKS.md](docs/HOW-IT-WORKS.md). Contribution rules are in
[CONTRIBUTING.md](CONTRIBUTING.md).

## License

Apache License 2.0 (see `LICENSE`). Third-party parts and data sources are listed in `NOTICE`.
