# Changelog

What's new in each release of Weather. The newest is at the top.

## 0.1.14

Forecast
- The "last 24 hours" charts show the right times. Station readings were shown in UTC, hours ahead of the clock. Points on every chart are now spaced by their time.
- When the nearest station sends no temperature, the next nearest station or the forecast fills it in, instead of "--". A station's reading more than three hours old is no longer shown as current; this hour's forecast takes its place, on the widgets, tile and wallpaper too.
- Hours that have passed and alerts that have ended are dropped, even when the forecast couldn't be refreshed.
- Rain already falling counts toward the next 24 hours' total.
- Every time is the place's own: sunrise and sunset, alerts, the moon's dates and when the forecast was updated, in the app and on the widgets. The time zone is named when it isn't your phone's.
- For a searched place in another time zone, the feels-like temperature, gusts, cloud cover and visibility match the right hour.
- In the evening the high is today's, from the station's readings, instead of tomorrow's. After midnight, yesterday's high, low, UV index and air quality are no longer shown as today's.
- The UV index can no longer be mistaken for the EPA's UV alert flag.
- Squalls, tornadoes and unidentified precipitation get a storm or rain icon instead of the sun.
- "Updated" gives the date when the forecast is from an earlier day.
- Alerts no longer say "What to do: null", and they show when they end if the weather service gives an expiry instead.
- The health advice for air quality that's unhealthy for sensitive groups, or worse, always shows.
- A slow search can't replace the results of a newer one, and a background refresh can't bring back the place you just switched from or travelled from.

Battery and speed
- The animated sky draws fewer frames, and rests while a details sheet is open.
- A refresh makes about half as many requests. Opening the app or turning the phone doesn't reload a forecast that's only minutes old, and coming back after a while does.
- A failed background refresh tries again only a few times, and only when that could help.
- A recent position is used again instead of asking for a new one, and a stalled network lookup no longer keeps GPS from trying.
- Refreshing no longer holds up the screen.

Widgets and wallpaper
- Widgets move on to the next hour even when the forecast refreshes less often than that or the phone is offline.
- Wind, fog, haze and ice on the live wallpaper are as strong as in the app. The wallpaper repaints only when the sky has changed.

Privacy
- Settings and your last location are left out of Android's backups.

## 0.1.13

Widgets
- Text no longer gets cut off when the wording is long or the phone's font size is large. Each line stays on one line and shrinks only when it has to.
- Long conditions use fewer words on the widgets and the Quick Settings tile, such as "Light Rain, Fog" for "Light Rain and Fog/Mist". The app itself shows the full wording.
- The rain and UV widget shows "Unhealthy for some" for the air quality category "Unhealthy for sensitive groups", which was too long to fit.

Settings and Search
- The clock and icons in the status bar are always readable there. Before, they could be white on a light page.

## 0.1.12

Location
- A new location button beside the refresh arrow switches the forecast from a searched place to where you are, and asks for location if it isn't allowed yet. Its centre is filled while the forecast follows your location.
- If your location or its forecast can't be loaded, the place you searched for stays, and a short note says why. "Use my location" in Settings works the same way.

## 0.1.11

Air quality
- Air quality now comes through the Weather relay, which holds the AirNow key, so the app no longer carries a key of its own. Your location is rounded to about 11 km before it's sent for air quality.
- If air quality can't be loaded, the notes say so instead of asking for a key.

## 0.1.10

Forecast
- The daily forecast no longer ends with an empty night. In the evening, the weather service hasn't forecast the seventh night yet, so the list shows six full days until it has; the card is now called Daily forecast.
- In a day's details, a long night forecast no longer squeezes the "Sky, night" label into one letter a line.

## 0.1.9

Sky and wallpaper
- The sky behind the forecast and the Now hour turn to night at sunset, even when the app was already open or left in the background, so they match the live wallpaper.
- Coming back to the app shows the newest forecast that was fetched in the background, the same one the wallpaper and widgets show.

Forecast
- Bigger weather icons in the next 24 hours and the 7-day forecast.
- Pull down from the top of the forecast to refresh it.
- The refresh arrow spins while the forecast loads, so you can see a refresh is happening.
- When a refresh fails, a short note at the bottom of the screen says so and the last forecast stays.

## 0.1.8

Look
- Colours now match your phone's Settings app: the page is a shade deeper, so cards stand out from it more clearly.
- The search bar is white in light mode, like the one in Settings. Dark mode keeps its search bar as before.

## 0.1.7

Forecast
- The 7-day forecast shows each day on two lines, daytime and night, each with its own conditions in the forecast's words, chance of rain, and the high or the low.
- The last day's night, which the forecast doesn't reach, takes its conditions and chance of rain from the hour-by-hour data, as its low already did.
- Days that have ended no longer stay in the 7-day forecast after midnight.
- Tapping a day shows the sky and the chance of rain for the day and the night separately.
- Now, at the start of the hourly forecast, matches the current conditions at the top of the screen and on the widgets: the same icon, wording and temperature.
- Tapping an hour shows the forecast's own wording for its sky.
- Each hour shows the sun or the moon by the real sunrise and sunset, judged at the middle of the hour.

Icons
- A new app icon, with a themed version that follows your wallpaper colours.
- New weather icons in the style of the app icon.
- 23 kinds of sky, up from 9. New: mostly cloudy, windy, haze, drizzle, showers, snow showers, sleet, freezing rain, rain and snow, and hail, with night versions wherever the sun or moon shows.
- Partly cloudy, mostly cloudy and cloudy show one, two and three clouds.
- A dry sky shows the windy icon when the wind reaches 25 mph.
- The precipitation card and page name sleet, freezing rain, rain and snow, and hail when they're likely.

Sky and wallpaper
- Each new kind of sky has its own sky behind the forecast and on the live wallpaper: racing clouds and wind streaks for windy, fine drizzle, lighter showers under a few clouds, icy rain with a glaze for freezing rain, ice pellets for sleet, rain and snow together, hailstones and lightning for hail, and warm bands for haze.

Widgets
- Settings can switch the widgets to white weather icons.

## 0.1.6

Current conditions
- The pressure card and page show whether the pressure is rising, steady or falling over the last 3 hours, and the weather that tends to follow.

Forecast
- The precipitation card and page say when rain, snow or storms are likely in the next 24 hours, or that none is expected.
- Tapping a day shows the forecast wind for the day and the night.
- Tapping an hour shows its chance of thunder and forecast visibility.
- Tapped cards open their sheet all the way, so nothing is hidden.

Precipitation
- A chance of thunder chart appears on the precipitation page when thunder is possible.
- The precipitation page lists the rain the nearest station measured over the last 3 and 6 hours.

Visibility
- The visibility page adds a forecast chart for the next 24 hours.

Alerts
- Tapping an alert also shows how urgent and how certain it is, and when it starts if it hasn't yet.

Sun and moon
- The sun and the moon each have their own page.
- The sun page shows solar noon and how high the sun gets.
- The moon page shows the days since the new moon and the dates of the next full and new moon.
- The sun and moon behind the forecast and on the wallpaper sit lower, clear of the search bar.

## 0.1.5

Current conditions
- Tap the big temperature for a new temperature page: how it compares with this time yesterday, the last 24 hours at the nearest station, and the forecast temperature and feels-like for the next 24 hours.
- The wind card shows gusts, and the wind page adds a chart of forecast gusts.
- The humidity card and page show the dew point and how humid the air feels, and the page adds a forecast chart for the next 24 hours.

Forecast
- Tapping a day shows the weather service's full wording for the day and the night.
- Tapping an hour shows its feels-like temperature, cloud cover, humidity, dew point, wind direction and gusts.

Precipitation
- The precipitation card shows the cloud cover now, and an ice line when ice is expected.
- The precipitation page adds a cloud cover chart, the expected ice, and the rain the nearest station measured in the last hour.

Alerts
- Tapping an alert shows what to do, the areas it covers and when it ends, in full paragraphs.

Sun and moon
- The sun page shows first and last light, the morning and evening golden hour, and how much the day length changed since the day before.

## 0.1.4

Current conditions
- When the weather station gives no description, the condition comes from this hour's forecast instead of showing "Unavailable".

Hourly forecast
- Each hour shows the sun or the moon from the real sunrise and sunset, so hours after an early sunset show the moon.

Widgets
- Switching widgets from a card to a transparent background removes the card.

## 0.1.3

Widgets
- Widgets on the home screen redraw when the forecast refreshes or a widget setting changes.
- Widget previews in the picker are centred and drawn at the same size as the placed widgets.

## 0.1.2

Widgets
- Switching between a card and a transparent background, or changing units, updates widgets already on the home screen.
- Each widget has its own name in the widget picker, and every preview shows there instead of "Couldn't add widget".
- The five-day widget uses more of its height, with less empty space above and below.

## 0.1.1

Widgets
- Each widget keeps its own layout after the app refreshes. Before, widgets could switch to showing only the temperature until they were removed and added again.

App
- Back on the forecast returns to the home screen.

## 0.1.0

The first release.

Current conditions
- The detail cards are cut into the favourite shapes from Dialtone and Contacts, and their icons sit in plain circles.
- Detail cards show a level or a dial where they have one: humidity and visibility fill from the bottom, and UV, air quality, wind, pressure and the moon's light show an arc.
- A "Feels like" temperature under the current temperature, from the station's heat index or wind chill. Shows the air temperature when the station reports neither.

Sky
- Overcast skies show the sun by day and the moon at night behind the clouds, rain, snow or fog, with separate day and night colours.
- The sky is a little darker so the current conditions text stays readable on every sky.
- The current conditions text switches between white and near-black depending on how light the sky behind it is.
- An animated sky behind the forecast screen, matching the weather and whether the sun is up. Cards are see-through over it.
- A live wallpaper of the current sky, still and repainted every ten minutes. Set it from Settings.

Detail pages
- Tapping the wind, air quality, visibility, sunrise or moon card opens a full page with a summary, a chart or scale, and a short explanation.
- The sun and moon page lets you pick any of the next five days.
- The visibility, humidity and pressure pages chart the last 24 hours from the nearest weather station.
- UV, humidity, pressure and precipitation now open full pages too.
- Optional background location in Settings, so the background refresh can use where you are while the app is closed.
- Rain and snow totals read the weather service's units, and show in inches.
- Charts show a scale with the top value and zero, a sentence saying what they show, and the highest and lowest values.
- Drag along a chart, or tap it, to read the value and time at that point.

Icons
- Colour weather icons, in the style of the stock Pixel weather app, drawn for this app.
- Six home-screen widgets: temperature, current conditions, five-day, hourly, rain and UV, and sun and moon. Settings chooses a card or a transparent background.

Details
- Tapping an alert, an hour, a day, the precipitation card or a detail card opens a sheet with more about it.
- Today's UV index peak, from the EPA.
- Current air quality from AirNow, once a key is added.
- Wind, humidity, visibility and pressure from the nearest weather station.

Precipitation
- A precipitation card with today's chance of rain and the rain and snow expected over 24 hours.

Sun and moon
- Sunrise, sunset and the moon's phase on the forecast screen, calculated on the phone.

Saved forecast and background refresh
- The last forecast is saved on the phone and shown straight away when the app opens.
- The forecast refreshes in the background, about once an hour by default. Settings offers every
  30 minutes, every hour, or every 2, 3 or 6 hours.

Search and settings
- A search bar at the top of the forecast screen, with a Settings button beside it, as in Calendar.
- Search for a street address in the United States to forecast for that place.
- Settings: Fahrenheit or Celsius (with mph or km/h, miles or kilometres, and inches or hectopascals),
  a way back to your own location, the data sources, and the app's version.

Forecast
- The forecast for where your phone is: the temperature now, its sky, and today's high and low.
- The next 24 hours in a row you can scroll sideways.
- A 7-day forecast, with each day's range on a shared bar.
- Active National Weather Service alerts, shown at the top when there are any.

Look
- Google Sans Flex and wallpaper colours in Material 3 Expressive, with rounded cards like the
  stock Pixel weather app.
