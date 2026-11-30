package app.forecast.weather.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Unit tests for the unit conversions shown on screen and for reading the Census address search
 * into places.
 */
class UnitsAndSearchTest {

    @Test
    fun temperaturesShowInTheChosenUnits() {
        assertEquals("52°", formatTemp(Units.Imperial, 52))
        assertEquals("11°", formatTemp(Units.Metric, 52))
        assertEquals("100°", formatTemp(Units.Metric, 212))
        assertEquals("--", formatTemp(Units.Metric, null))
    }

    @Test
    fun windVisibilityAndPressureConvert() {
        assertEquals("10 mph", formatWind(Units.Imperial, 10))
        assertEquals("16 km/h", formatWind(Units.Metric, 10))
        assertEquals("10.0 mi", formatVisibility(Units.Imperial, 10.0))
        assertEquals("16.1 km", formatVisibility(Units.Metric, 10.0))
        assertEquals("30.00 in", formatPressure(Units.Imperial, 30.0))
        assertEquals("1016 hPa", formatPressure(Units.Metric, 30.0))
    }

    @Test
    fun matchedAddressBecomesCityAndState() {
        assertEquals(
            "Washington, DC",
            CensusApi.shortName("1600 PENNSYLVANIA AVE NW, WASHINGTON, DC, 20500"),
        )
        assertEquals("New York, NY", CensusApi.shortName("1 EXAMPLE ST, NEW YORK, NY, 10001"))
        assertEquals("Somewhere", CensusApi.shortName("Somewhere"))
    }

    @Test
    fun geocoderResponseReadsCoordinatesAsLatitudeAndLongitude() {
        val body = """{"result":{"addressMatches":[{"matchedAddress":"1600 PENNSYLVANIA AVE NW, WASHINGTON, DC, 20500",
            "coordinates":{"x":-77.0365,"y":38.8977}}]}}"""
        val places = CensusApi.parseMatches(body)
        assertEquals(1, places.size)
        assertEquals(38.8977, places[0].lat, 0.0001)
        assertEquals(-77.0365, places[0].lon, 0.0001)
        assertEquals("Washington, DC", places[0].name)
    }

    @Test
    fun noMatchesGivesAnEmptyList() {
        assertEquals(emptyList<Place>(), CensusApi.parseMatches("""{"result":{"addressMatches":[]}}"""))
    }
}
