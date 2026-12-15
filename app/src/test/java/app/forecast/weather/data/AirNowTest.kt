package app.forecast.weather.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** The relay address the app asks for air quality, and how AirNow's records become one reading. */
class AirNowTest {

    @Test
    fun locationIsRoundedBeforeItIsSent() {
        assertEquals(
            "https://relay.example/airquality?lat=42.4&lon=-71.1",
            AirNowApi.requestUrl("https://relay.example", 42.3601, -71.0589),
        )
    }

    @Test
    fun trailingSlashOnTheRelayIsIgnored() {
        assertEquals(
            "https://relay.example/airquality?lat=21.3&lon=-157.9",
            AirNowApi.requestUrl("https://relay.example/", 21.3069, -157.8583),
        )
    }

    @Test
    fun worstPollutantForTodayIsShown() {
        val today = LocalDate.now(ZoneId.systemDefault())
        val json = """[
            {"dateForecast":"$today","parameterName":"O3","aqi":35,"categoryNumber":1,"reportingArea":"Boston"},
            {"dateForecast":"$today","parameterName":"PM2.5","aqi":61,"categoryNumber":2,"reportingArea":"Boston"},
            {"dateForecast":"${today.plusDays(1)}","parameterName":"PM2.5","aqi":160,"categoryNumber":4,"reportingArea":"Boston"}
        ]"""
        val air = AirNowApi.parseCurrent(json)!!
        assertEquals(61, air.aqi)
        assertEquals("PM2.5", air.pollutant)
        assertEquals("Boston", air.reportingArea)
    }

    @Test
    fun categoryOnlyRecordHasNoNumber() {
        val today = LocalDate.now(ZoneId.systemDefault())
        val air = AirNowApi.parseCurrent("""[{"dateForecast":"$today","aqi":-1,"categoryNumber":3}]""")!!
        assertNull(air.aqi)
        assertEquals("Unhealthy for sensitive groups", air.category)
    }

    @Test(expected = java.io.IOException::class)
    fun emptyAnswerIsAnError() {
        AirNowApi.parseCurrent("[]")
    }
}
