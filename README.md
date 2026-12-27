# Weather

A forecast app for Android 16 and later, for the United States. It shows the forecast for where
the phone is, in the style of the stock Pixel weather app: a large temperature, the next 24 hours,
a daily list of up to seven days, and cards for UV, air quality, wind, humidity, visibility and pressure.

- **Official sources.** Forecasts, observations and alerts come from the National Weather
  Service. UV comes from the EPA, air quality from the EPA's AirNow service, and county names from
  the U.S. Census Bureau.
- **No accounts, no keys in the app.** Nothing to sign up for. AirNow needs a key, which the
  [weather relay](https://github.com/jawsh207/weather-relay) holds, so the app carries no key.
- **Stored on the phone.** The app keeps your units, any place you searched for, how often to
  refresh, and the forecast it last loaded, in its private storage. It also keeps your last
  location, so the background refresh can fall back to it when it can't read your position. Nothing is sent
  to any service except the forecast requests themselves.
- **Modern look.** Jetpack Compose and Material 3 Expressive, wallpaper colours and Google Sans
  Flex, shared with [Calendar](https://github.com/jawsh207/Calendar).

## Screenshots

<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="200" alt="The forecast, over an animated sky"> <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="200" alt="Daily forecast"> <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="200" alt="Humidity, with charts">

<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="200" alt="UV index"> <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5.png" width="200" alt="The forecast in the dark theme">

Taken on an emulator by the Screenshots workflow (`.github/workflows/screenshots.yml`).

## Using it

On first launch the app asks for location. Without it the app can't know where to forecast, so
it shows a button to allow it. Pull down from the top of the forecast, or use the refresh button, to reload it. The refresh arrow spins while the forecast loads, and a short note says so if it couldn't refresh.

- **Top:** a search bar and a Settings button, as in Calendar. Tap the search bar, type a street
  address in the United States and press search on the keyboard. Tap a match to forecast for that
  place. The Census geocoder matches street addresses best, so a bare city name may find nothing.
- **Place:** the city and state from the weather service (or the county if the service doesn't
  name a city), and when the forecast was last updated. The location button beside it switches from
  a searched place to where you are, asking for location if it isn't allowed yet. Its centre is
  filled while the forecast follows your location. If your location or its forecast can't be
  loaded, the searched place stays.
- **Alerts:** any active warning or watch for the place, shown in red above the forecast.
- **Next 24 hours:** each hour's sky, temperature and chance of rain, scrolling sideways.
- **Daily forecast:** seven days, or six in the evening, when the weather service hasn't forecast
  the seventh night yet. Two lines a day: the day's sky in words, its chance of rain and the high,
  then the night's sky, its chance of rain and the low.
- **Detail cards:** today's UV peak, the current air quality, wind, humidity, visibility,
  pressure, precipitation, and sunrise or moon each open a full page with a chart or scale and a
  short explanation. Alerts, hours and days open a sheet.
- **Icons:** colour icons in the style of the app icon, drawn for this app, for 23 kinds of sky, with
  day and night versions wherever the sun or moon shows: clear, partly, mostly and fully cloudy,
  windy, fog, haze, drizzle, rain, showers, thunderstorms, snow, snow showers, sleet, freezing rain,
  rain and snow, and hail.
- **Widgets:** six home-screen widgets (temperature, current conditions, five-day, hourly, rain and UV, sun and moon). Settings chooses a card or a transparent background for them, and colour or white icons. A Quick Settings tile shows the current conditions and feels-like temperature.
- **Details:** tap an alert, an hour, a day, the precipitation card or any detail card to see
  more about it.
- **Precipitation:** today's chance of rain, and the rain and snow expected over the next 24 hours
  from the weather service's grid data.
- **Sun and moon:** sunrise, sunset and the moon's phase are worked out on the phone from your
  place and the date, so they work offline.
- **Sky:** the forecast screen has an animated sky behind it, matching the weather and whether the sun is up. It turns to night at sunset while the app is open, and the "Now" hour turns with it. Cards are see-through over it.
- **Live wallpaper:** Settings can set the current sky as a still home-screen wallpaper. It repaints every ten minutes and doesn't animate.
- **Background refresh:** the forecast is refreshed about once an hour while the phone has a
  connection. Settings lets you choose every 30 minutes, every hour, or every 2, 3 or 6 hours.
  Each refresh checks where you are first. Android can run it later than planned to save battery.
  Background location is optional: allow it in Settings to refresh from where you are when the app
  is closed. Without it, the refresh uses the last place it saw you.
- **Settings:** choose Fahrenheit, mph and miles, or Celsius, km/h and kilometres. Go back to
  your own location after searching for a place, as the location button does. The screen also lists the data sources and
  whether air quality is set up in this build.
- **Notes:** anything that couldn't be loaded, such as air quality when the relay can't be reached, is listed here
  rather than leaving an empty card.

## Data sources and terms

| Service | Used for | Key |
| --- | --- | --- |
| National Weather Service (api.weather.gov) | Forecasts, current conditions, alerts, city and state name | None; the app identifies itself with a User-Agent header |
| EPA Envirofacts (data.epa.gov) | Today's UV index peak, by city and state | None |
| EPA AirNow (airnowapi.org), through the weather relay | Today's air quality forecast for the area | Held by the relay; see below |
| U.S. Census Bureau geocoder | County name when no city is given | None |

The app uses only the current conditions and stores none of the data it receives.

## Building

Install JDK 21 and the Android SDK (Android 16 platform). Then:

```sh
./gradlew :app:testDebugUnitTest   # unit tests
./gradlew :app:assembleDebug       # debug APK in app/build/outputs/apk/debug/
```

Debug builds are dev builds: they install as "Weather Dev" (`app.forecast.weather.dev`) beside the
official app rather than replacing it, with their own settings, widgets and tile. They're signed
with the throwaway key in `app/dev.keystore`, so each dev build installs over the previous one.
The key isn't secret and is never used for releases.

### Air quality and the weather relay

AirNow needs a key. So that no key ships in the app, air quality goes through the
[weather relay](https://github.com/jawsh207/weather-relay), a small Cloudflare Worker that holds
the key, adds it to the request and passes AirNow's answer back unchanged. The app sends the
relay only the location, rounded to about 11 km; the relay keeps no logs and caches each area's
answer for an hour, so the key stays far below AirNow's hourly limit.

Builds use `https://weather-relay.jawsh-aed.workers.dev` by default. To use your own relay, set it
in `local.properties` in the project root, or in the `AIR_QUALITY_RELAY` environment variable in CI:

```properties
airquality.relay=https://weather-relay.example.workers.dev
```

An empty value builds the app without air quality; the air-quality card then says so.

## Permissions

| Permission | Why |
| --- | --- |
| Internet | Fetching the forecasts and searching for addresses |
| Coarse and fine location | Finding the phone's position for the forecast |
| Background location (optional) | Refreshing the forecast from where you are while the app is closed. Allowed from Settings |

## Documentation

For what each part of the app does and which file it lives in, see
[docs/HOW-IT-WORKS.md](docs/HOW-IT-WORKS.md). Contribution rules are in
[CONTRIBUTING.md](CONTRIBUTING.md).

## Zapstore

Weather is set up for [Zapstore](https://zapstore.dev), the Nostr app store. `zapstore.yaml` is
the listing: where releases come from (each GitHub release's signed `weather-vX.Y.Z-DATE.apk` and its notes)
and the text the store shows.

Releases reach Zapstore through **Actions › Zapstore publish**, run from a phone after each
release. Zapstore won't take the same build twice, so changes to the listing go out with the next
release. It needs a signer app that holds your Nostr key, such as Amber or nsec.app:

1. In the signer, make a bunker connection and copy its `bunker://` link.
2. Here, under **Settings › Secrets and variables › Actions**, add it as a secret named
   `SIGN_WITH`. The same link works for every app and every run.
3. Open **Actions › Zapstore publish › Run workflow**, give your `npub` and run it. Keep the
   signer open: it asks you to approve the connection, within three minutes, then each
   signature.

The first run also claims the app for your key, signing Zapstore's claim with the release key
from this repository's secrets; the key never leaves the run. A claim lasts about two years.
The run builds Zapstore's own publishing tool, zsp, with one added file
(`.github/zapstore/ci_proof_signer.go`) that does that signing. A small patch beside it
(`zsp-signer.patch`) keeps a relay that is down from blocking the request to your signer. The listing shows on zapstore.dev a few minutes
after a run. **Dry run** checks everything (listing, APK, claim) without a signer and sends
nothing.

**Zapstore claim** does the claim alone, for the **Claim this app** button on zapstore.dev:
paste the message it asks you to sign into **Actions › Zapstore claim › Run workflow**, then
copy the `signature:` and `cert:` lines from the run's summary back into the claim dialog.

## License

Apache License 2.0 (see `LICENSE`). Third-party parts and data sources are listed in `NOTICE`.

The app carries these texts too, in `app/src/main/assets/licenses/`. When `LICENSE` or `NOTICE`
changes, copy it there as `LICENSE.txt` or `NOTICE.txt`.
